package htl.steyr.uno.server.serverconnection;

import htl.steyr.uno.User;
import htl.steyr.uno.requests.client.SendChatMessageRequest;
import htl.steyr.uno.requests.server.*;
import lombok.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class Lobby {

    private final Server server;
    @Getter(AccessLevel.PACKAGE) private Integer lobbyId;

    @Getter(AccessLevel.PACKAGE) @Setter(AccessLevel.PACKAGE) private Integer status = 0; // 0 = waiting for players, 1 = full, 2 = in game
    @Getter @Setter private Integer mode = 0; // 0 = UNO Classic, 1 = UNO Does
    @Getter @Setter private Integer type = 2; // 0 = open, 1 = on_request, 2 = only_code

    @Getter(AccessLevel.PACKAGE) private final List<ServerSocketConnection> connections = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, PendingJoinRequest> pendingJoinRequests = new HashMap<>();
    @Getter(AccessLevel.PACKAGE) private final GameLogic gameLogic = new GameLogic(this);

    private static final Set<String> ALLOWED_EMOJI_REACTIONS = Set.of("🖕", "❤️", "😠", "😭");
    private static final ScheduledExecutorService START_COUNTDOWN_EXECUTOR =
            Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "lobby-start-countdown");
                thread.setDaemon(true);
                return thread;
            });
    private ScheduledFuture<?> startCountdownTask;
    private long startCountdownGeneration;


    /**
     * Creates a new lobby with a random ID and adds it to the server's list of lobbies.
     * The lobby ID is generated randomly and checked for uniqueness against existing lobbies on the server.
     * If a duplicate ID is generated, the process is repeated until a unique ID is found.
     * The lobby is initialized with a status of 0 (waiting for players) and the lobby information is updated accordingly.
     * The new lobby is then added to the server's list of lobbies.
     *
     * @param server
     */
    Lobby(Server server) {
        this.server = server;

        do {
            lobbyId = ThreadLocalRandom.current().nextInt(100000, 1000000);
        } while (server.getLobbies().stream().anyMatch(lobby -> Objects.equals(lobby.getLobbyId(), lobbyId)));

        System.out.println("Created lobby with ID: " + lobbyId);
        server.getLobbies().add(this);
    }

    LobbyInfoResponse getLobbyInfoResponse() {
        synchronized (connections) {
            List<User> users = connections.stream().map(ServerSocketConnection::getUser).toList();
            return new LobbyInfoResponse(lobbyId, status, mode, type, users);
        }
    }

    static void broadcastLobbyList(Server server) {
        GetAllLobbiesResponse response = getLobbyListResponse(server);
        List<ServerSocketConnection> clientConnections = server.getClientConnections();
        synchronized (clientConnections) {
            for (ServerSocketConnection connection : clientConnections) {
                if (connection.getUser() != null) {
                    connection.sendMessage(response);
                }
            }
        }
    }

    static void sendLobbyListTo(Server server, ServerSocketConnection connection) {
        connection.sendMessage(getLobbyListResponse(server));
    }

    private static GetAllLobbiesResponse getLobbyListResponse(Server server) {
        List<Lobby> lobbySnapshot;
        List<Lobby> lobbies = server.getLobbies();
        synchronized (lobbies) {
            lobbySnapshot = new ArrayList<>(lobbies);
        }
        ArrayList<LobbyInfoResponse> lobbyInfos = lobbySnapshot.stream()
                .map(Lobby::getLobbyInfoResponse)
                .collect(Collectors.toCollection(ArrayList::new));
        return new GetAllLobbiesResponse(lobbyInfos);
    }

    void updateJoined() {
        checkStatus();
        sendInfoToAll(getLobbyInfoResponse());
        broadcastLobbyList(server);
        checkAllPlayersReady();
    }


    void sendChatMessage(SendChatMessageRequest obj) {
        sendInfoToAll(new ReceiveChatMessageResponse(obj.message(), obj.user()));
    }

    boolean addPendingJoinRequest(String username, ServerSocketConnection connection, UserRequestsJoinLobbyResponse response) {
        synchronized (pendingJoinRequests) {
            if (pendingJoinRequests.containsKey(username)) {
                return false;
            }
            pendingJoinRequests.put(username, new PendingJoinRequest(connection, response));
            return true;
        }
    }

    ServerSocketConnection removePendingJoinRequest(String username) {
        synchronized (pendingJoinRequests) {
            PendingJoinRequest request = pendingJoinRequests.remove(username);
            return request == null ? null : request.connection();
        }
    }

    boolean removePendingJoinRequest(String username, UserRequestsJoinLobbyResponse response) {
        synchronized (pendingJoinRequests) {
            PendingJoinRequest request = pendingJoinRequests.get(username);
            if (request == null || request.response() != response) {
                return false;
            }
            pendingJoinRequests.remove(username);
            return true;
        }
    }

    private record PendingJoinRequest(ServerSocketConnection connection, UserRequestsJoinLobbyResponse response) { }

    void sendEmojiReaction(ServerSocketConnection sender, String emoji) {
        if (sender == null || !connections.contains(sender)) {
            return;
        }

        if (!ALLOWED_EMOJI_REACTIONS.contains(emoji)) {
            return;
        }

        sendInfoToAll(new EmojiReactionResponse(emoji, sender.getUser().getUsername()));
    }


    void playerLeft(ServerSocketConnection connection) {
        playerLeft(connection, false);
    }

    void playerLeft(ServerSocketConnection connection, boolean announce) {
        if (connection == null) {
            return;
        }

        User user = connection.getUser();
        connection.setReady(false);
        connections.remove(connection);

        try {
            if (user != null && user.getUsername() != null) {
                if (status != null && status == 2) {
                    getGameLogic().handlePlayerLeft(user.getUsername());
                } else {
                    getGameLogic().getPlayers().removeIf(player -> player.getUsername().equals(user.getUsername()));
                }
            }
        } catch (Exception e) {
            System.out.println("Error removing player from game logic: " + e.getMessage());
        }

        if (announce && user != null && user.getUsername() != null) {
            sendInfoToAll(new ReceiveChatMessageResponse(
                    "Spieler '" + user.getUsername() + "' hat die Lobby verlassen.",
                    user
            ));
        }

        updateJoined();
    }

    void kickPlayer(ServerSocketConnection requester, String username) {
        synchronized (connections) {
            if (connections.isEmpty() || connections.getFirst() != requester || username == null
                    || status == null || status == 2) {
                return;
            }

            ServerSocketConnection target = connections.stream()
                    .filter(connection -> connection != requester)
                    .filter(connection -> connection.getUser() != null)
                    .filter(connection -> username.equals(connection.getUser().getUsername()))
                    .findFirst()
                    .orElse(null);
            if (target != null) {
                playerLeft(target);
                target.sendMessage(new KickPlayerFromLobbyResponse());
                sendInfoToAll(new ReceiveChatMessageResponse(
                        "Spieler '" + username + "' hat die Lobby verlassen.",
                        requester.getUser()
                ));
            }
        }
    }


    private void checkStatus() {
        if (Objects.equals(status, 2)) {
            return;
        }

        if (connections.size() >= 4) {
            setStatus(1);
        } else {
            setStatus(0);
        }
    }

    void startGame() {
        if (startCountdownTask != null) {
            startCountdownTask.cancel(false);
            startCountdownTask = null;
        }
        startCountdownGeneration++;
        setStatus(2);
        LobbyInfoResponse response = getLobbyInfoResponse();
        getGameLogic().createGame(response.users());
        synchronized (connections) {
            connections.forEach(connection -> connection.setReady(false));
        }
        sendInfoToAll(new StartGameResponse(gameLogic.getPlayersAsEnemies()));
        updateJoined();
    }


    void sendInfoToAll(Object message) {
        synchronized (connections) {
            List<ServerSocketConnection> failedConnections = new ArrayList<>();
            for (var c : connections) {
                try {
                    c.sendMessage(message);
                } catch (Exception e) {
                    failedConnections.add(c);
                }
            }

            for (var failedConnection : failedConnections) {
                playerLeft(failedConnection);
            }
        }
    }

    void checkAllPlayersReady() {
        synchronized (connections) {
            if (Objects.equals(status, 2)) {
                return;
            }

            boolean allReady = connections.size() >= 2 && connections.stream()
                    .map(ServerSocketConnection::getUser)
                    .allMatch(user -> user != null && user.isReady());

            if (!allReady) {
                if (startCountdownTask != null) {
                    startCountdownTask.cancel(false);
                    startCountdownTask = null;
                    startCountdownGeneration++;
                    sendInfoToAll(new GameStartCountdownResponse(false));
                }
                return;
            }

            if (startCountdownTask != null) {
                return;
            }

            long generation = ++startCountdownGeneration;
            sendInfoToAll(new GameStartCountdownResponse(true));
            startCountdownTask = START_COUNTDOWN_EXECUTOR.schedule(() -> {
                synchronized (connections) {
                    if (generation != startCountdownGeneration || startCountdownTask == null) {
                        return;
                    }

                    startCountdownTask = null;
                    boolean stillAllReady = connections.size() >= 2 && connections.stream()
                            .map(ServerSocketConnection::getUser)
                            .allMatch(user -> user != null && user.isReady());
                    if (stillAllReady && !Objects.equals(status, 2)) {
                        startGame();
                    } else {
                        sendInfoToAll(new GameStartCountdownResponse(false));
                    }
                }
            }, 5, TimeUnit.SECONDS);
        }
    }


    @Override
    public String toString() {
        return "Lobby{" +
                "lobbyId=" + lobbyId +
                ", connections=" + connections.size() +
                '}';
    }


    boolean canJoin() {
        return status == 0;
    }

    void addConnection(ServerSocketConnection connection) {
        connection.setReady(false);
        connections.add(connection);
    }
    void removeConnection(ServerSocketConnection connection) {
        connections.remove(connection);
    }

}
