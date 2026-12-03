package htl.steyr.uno.server.serverconnection;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

/**
 * A code sent by email. It is only valid for the owner it was created for: the username when resetting a
 * password, the email address when creating an account.
 */
class VerificationCode {

    static final int MAX_WRONG_CODES = 5;
    static final long CODE_VALID_MILLIS = 10 * 60 * 1000;
    static final long REQUEST_COOLDOWN_MILLIS = 60 * 1000;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /** Time of the last password reset request per username, shared by all connections. */
    private static final Map<String, Long> LAST_REQUESTS = new HashMap<>();

    private final String owner;
    private final int code;
    private final long requestTime;
    private int wrongCodes;

    VerificationCode(String owner, long requestTime) {
        this(owner, SECURE_RANDOM.nextInt(900000) + 100000, requestTime);
    }

    VerificationCode(String owner, int code, long requestTime) {
        this.owner = owner;
        this.code = code;
        this.requestTime = requestTime;
    }

    /**
     * Allows one password reset request per account and minute. Otherwise, the limit of wrong codes could be bypassed
     * by opening new connections.
     */
    static synchronized boolean registerRequest(String username, long now) {
        Long lastRequest = LAST_REQUESTS.get(username);
        if (lastRequest != null && now - lastRequest < REQUEST_COOLDOWN_MILLIS) {
            return false;
        }
        LAST_REQUESTS.put(username, now);
        return true;
    }

    /**
     * Checks the code. It is rejected once it has expired or too many wrong codes were entered.
     */
    synchronized boolean isCodeValid(Integer enteredCode, long now) {
        if (wrongCodes >= MAX_WRONG_CODES || now - requestTime > CODE_VALID_MILLIS) {
            return false;
        }
        if (enteredCode == null || enteredCode != code) {
            wrongCodes++;
            return false;
        }
        return true;
    }

    String getCode() {
        return String.valueOf(code);
    }

    boolean isCoolingDown(long now) {
        return now - requestTime < REQUEST_COOLDOWN_MILLIS;
    }

    String getOwner() {
        return owner;
    }
}
