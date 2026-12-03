package htl.steyr.uno.requests.server;

import java.io.Serializable;

public record GameStartCountdownResponse(boolean active) implements Serializable {
}
