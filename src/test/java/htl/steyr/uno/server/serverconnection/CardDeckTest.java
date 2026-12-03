package htl.steyr.uno.server.serverconnection;

import htl.steyr.uno.GameTableClasses.Card;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class CardDeckTest {
    @Test
    void refillKeepsTopDiscardCardOnDiscardPile() {
        CardDeck deck = new CardDeck();
        Card previousTop = new Card(3, "red");
        Card currentTop = new Card(5, "blue");
        deck.returnCardToDiscordPile(previousTop);
        deck.returnCardToDiscordPile(currentTop);

        deck.refill();

        assertSame(currentTop, deck.getTopDiscardCard());
    }

    @Test
    void deckContainsTwoCopiesOfEachVioletPenaltyCard() {
        CardDeck deck = new CardDeck();
        int x2Count = 0;
        int selfBlockCount = 0;
        Card card;

        while ((card = deck.getCardFromStack()) != null) {
            if ("violett".equals(card.getCardColour()) && card.getCardValue() == 15) {
                x2Count++;
            } else if ("violett".equals(card.getCardColour()) && card.getCardValue() == 16) {
                selfBlockCount++;
            }
        }

        assertEquals(2, x2Count);
        assertEquals(2, selfBlockCount);
    }
}
