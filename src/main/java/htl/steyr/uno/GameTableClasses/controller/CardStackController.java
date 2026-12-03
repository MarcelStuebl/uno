package htl.steyr.uno.GameTableClasses.controller;

import htl.steyr.uno.GameTableClasses.Card;
import htl.steyr.uno.GameTableClasses.GameTable;
import htl.steyr.uno.GameTableClasses.Player;
import htl.steyr.uno.UiStyleUtil;
import htl.steyr.uno.requests.server.GameTurnResponse;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.util.Duration;

import java.util.Objects;

public class CardStackController {
    private Card topCard;
    private StackPane visual;
    private GameTable gameTable;

    public CardStackController(GameTable gameTable) {
        this.visual = new StackPane();
        this.visual.setPrefSize(137, 192);
        this.visual.setMaxSize(137, 192);
        this.visual.setStyle("-fx-background-color: transparent;" + "-fx-border-color: transparent;");
        this.gameTable = gameTable;
    }

    public StackPane getVisual() {
        return visual;
    }


    public void layCard(Card c, Button handButton, Player p) {
        if (c == null) return;

        if (!p.isCurrentTurn()) {
            shakeHandButton(handButton);
            return;
        }

        GameTurnResponse turnResponse = getGameTable().getGameTurnResponse();
        Integer currentPenalty = turnResponse != null ? turnResponse.drawPenaltyValue() : 0;
        String currentColor = turnResponse != null ? turnResponse.currentColor() : null;
        Card top = getTopCard();

        if (currentPenalty != null && currentPenalty > 0
                && top != null && "violett".equals(top.getCardColour()) && top.getCardValue() == 15) {
            shakeHandButton(handButton);
            return;
        }

        if (currentPenalty != null && currentPenalty > 0) {
            boolean isPenaltyCard = c.getCardValue() == 12 || c.getCardValue() == 14;
            boolean isSpecialPenaltyCard = "violett".equals(c.getCardColour())
                    && (c.getCardValue() == 15 || c.getCardValue() == 16);
            if (!isPenaltyCard && !isSpecialPenaltyCard) {
                shakeHandButton(handButton);
                return;
            }

            if (isSpecialPenaltyCard) {
                getGameTable().getGameLogic().playCard(c, currentPenalty);
                return;
            }

            // +2 on +4 is not allowed.
            if (top != null && top.getCardValue() == 14 && c.getCardValue() == 12) {
                shakeHandButton(handButton);
                return;
            }

            if (c.getCardValue() == 12) {
                getGameTable().getGameLogic().playCard(c, currentPenalty + 2);
                return;
            }
        } else if ("violett".equals(c.getCardColour())) {
            shakeHandButton(handButton);
            return;
        }

        // Keine Karte auf dem Stapel — erste Karte legen
        if (top == null) {
            if (c.getCardColour().equals("black")) {
                showColorSelection(c, p);
                return;
            }
            getGameTable().getGameLogic().playCard(c, 0);
            return;
        }

        if (c.getCardColour().equals("black")) {
            if (currentColor != null && !currentColor.isBlank() && c.getCardValue() == 13 && currentPenalty != null && currentPenalty > 0) {
                shakeHandButton(handButton);
                return;
            }
            showColorSelection(c, p);
            return;
        }

        String effectiveTopColor = top.getCardColour();
        if (top.getCardColour().equals("black")) {
            if (currentColor != null && !currentColor.isBlank()) {
                effectiveTopColor = currentColor;
            } else if (top.getChosenColour() != null && !top.getChosenColour().isBlank()) {
                effectiveTopColor = top.getChosenColour();
            }
        }

        boolean colorMatch = c.getCardColour().equals(effectiveTopColor);
        boolean valueMatch = c.getCardValue() == top.getCardValue();

        if (!colorMatch && !valueMatch) {
            shakeHandButton(handButton);
            return;
        }

        Integer drawPenaltyForThisCard = 0;
        if (c.getCardValue() == 12) {
            drawPenaltyForThisCard = (currentPenalty != null ? currentPenalty : 0) + 2;
        }

        getGameTable().getGameLogic().playCard(c, drawPenaltyForThisCard);
    }


    private void showColorSelection(Card card, Player player) {
        Platform.runLater(() -> {

            StackPane overlay = new StackPane();
            overlay.setStyle("-fx-background-color: rgba(10,10,10,0.8);");

            VBox container = new VBox(30);
            container.setAlignment(Pos.CENTER);

            Text title = new Text("FARBE WÄHLEN");
            title.setFont(Font.font("Arial", FontWeight.EXTRA_BOLD, 32));
            title.setFill(Color.WHITE);

            HBox cardsBox = new HBox(25);
            cardsBox.setAlignment(Pos.CENTER);

            String[] colorList = {"red", "yellow", "green", "blue"};
            String[] colorNames = {"ROT", "GELB", "GRÜN", "BLAU"};
            String[] colorCodes = {"#c62828", "#f9a825", "#2e7d32", "#1565c0"};

            for (int i = 0; i < colorList.length; i++) {
                String selectedColor = colorList[i];
                String name = colorNames[i];
                String color = colorCodes[i];

                StackPane cardTile = new StackPane();
                cardTile.setPrefSize(120, 160);
                cardTile.setStyle("""
                        -fx-background-radius: 15;
                        -fx-border-radius: 15;
                        -fx-border-color: white;
                        -fx-border-width: 2;
                        """ + "-fx-background-color: " + color + ";");

                Text label = new Text(name);
                label.setFill(Color.WHITE);
                label.setFont(Font.font("Arial", FontWeight.BOLD, 18));
                cardTile.getChildren().add(label);

                cardTile.setOnMouseEntered(e -> {
                    cardTile.setScaleX(1.1);
                    cardTile.setScaleY(1.1);
                    cardTile.setOpacity(0.9);
                });
                cardTile.setOnMouseExited(e -> {
                    cardTile.setScaleX(1);
                    cardTile.setScaleY(1);
                    cardTile.setOpacity(1);
                });

                cardTile.setOnMouseClicked(e -> {
                    card.setChosenColour(selectedColor);

                    int drawPenaltyForThisCard = 0;
                    Integer currentPenalty = getGameTable().getGameTurnResponse() != null ? getGameTable().getGameTurnResponse().drawPenaltyValue() : 0;

                    if (card.getCardValue() == 13) {
                        drawPenaltyForThisCard = 0;
                    } else if (card.getCardValue() == 14) {
                        drawPenaltyForThisCard = (currentPenalty != null ? currentPenalty : 0) + 4;
                    }

                    getGameTable().getGameLogic().playCard(card, drawPenaltyForThisCard);

                    gameTable.getRoot().getChildren().remove(overlay);
                });

                cardsBox.getChildren().add(cardTile);
            }

            container.getChildren().addAll(title, cardsBox);
            overlay.getChildren().add(container);
            gameTable.getRoot().getChildren().add(overlay);
        });
    }

    public void addToStack(Card c) {
        this.topCard = c;

        visual.getChildren().clear();

        String path;
        if (c.getCardColour().equals("black") && c.getChosenColour() != null && !c.getChosenColour().isBlank()) {
            path = "/htl/steyr/uno/Uno_Cards/black/black" + c.getCardValue() + "-" + c.getChosenColour() + ".png";
        } else {
            path = "/htl/steyr/uno/Uno_Cards/" + c.getCardColour() + "/" + c.getCardColour() + c.getCardValue() + ".png";
        }

        ImageView iv = new ImageView(new Image(Objects.requireNonNull(getClass().getResourceAsStream(path))));
        iv.setFitWidth(137);
        iv.setFitHeight(192);
        iv.setPreserveRatio(true);
        UiStyleUtil.applyRoundedCardClip(iv, 137, 192, 18);
        visual.getChildren().add(iv);

        ScaleTransition st = new ScaleTransition(Duration.millis(200), visual);
        st.setFromX(0.8);
        st.setFromY(0.8);
        st.setToX(1.0);
        st.setToY(1.0);
        st.play();
    }

    public void shakeHandButton(Button cardBtn) {
        TranslateTransition tt = new TranslateTransition(Duration.millis(50), cardBtn);
        tt.setFromX(0f);
        tt.setByX(10f);
        tt.setCycleCount(4);
        tt.setAutoReverse(true);
        tt.playFromStart();
    }

    public Card getTopCard() {
        return topCard;
    }

    private GameTable getGameTable() {
        return gameTable;
    }
}