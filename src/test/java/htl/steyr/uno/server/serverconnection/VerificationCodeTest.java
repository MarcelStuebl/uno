package htl.steyr.uno.server.serverconnection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VerificationCodeTest {

    private static final long NOW = 1_000_000_000L;
    private final VerificationCode request = new VerificationCode("alice", 123456, NOW);

    @Test
    void acceptsOnlyTheSentCode() {
        assertFalse(request.isCodeValid(654321, NOW));
        assertFalse(request.isCodeValid(null, NOW));
        assertTrue(request.isCodeValid(123456, NOW));
        assertEquals("alice", request.getOwner());
    }

    @Test
    void rejectsExpiredCode() {
        assertTrue(request.isCodeValid(123456, NOW + VerificationCode.CODE_VALID_MILLIS));
        assertFalse(request.isCodeValid(123456, NOW + VerificationCode.CODE_VALID_MILLIS + 1));
    }

    @Test
    void rejectsCorrectCodeAfterTooManyWrongCodes() {
        for (int i = 0; i < VerificationCode.MAX_WRONG_CODES; i++) {
            assertFalse(request.isCodeValid(i, NOW));
        }
        assertFalse(request.isCodeValid(123456, NOW));
    }

    @Test
    void generatedCodeHasSixDigitsAndIsValid() {
        VerificationCode generated = new VerificationCode("alice@example.com", NOW);
        assertTrue(generated.getCode().matches("[1-9][0-9]{5}"));
        assertTrue(generated.isCodeValid(Integer.valueOf(generated.getCode()), NOW));
    }

    @Test
    void limitsRequestsPerAccount() {
        assertTrue(VerificationCode.registerRequest("bob", NOW));
        assertFalse(VerificationCode.registerRequest("bob", NOW + 1));
        assertTrue(VerificationCode.registerRequest("carol", NOW + 1));
        assertTrue(VerificationCode.registerRequest("bob", NOW + VerificationCode.REQUEST_COOLDOWN_MILLIS));
    }
}
