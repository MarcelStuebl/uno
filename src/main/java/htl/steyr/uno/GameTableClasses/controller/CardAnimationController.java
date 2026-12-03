package htl.steyr.uno.GameTableClasses.controller;

import htl.steyr.uno.GameTableClasses.Card;
import htl.steyr.uno.UiStyleUtil;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Lets cards fly between the piles and the players' hands. The flying cards live in their own
 * transparent layer above the table, so the layout of the table does not affect them.
 * All methods must be called on the JavaFX thread.
 */
public final class CardAnimationController {
    private static final double CARD_WIDTH = 137;
    private static final double CARD_HEIGHT = 192;
    private static final double LIFT_SCALE = 1.15;
    private static final double TILT_ANGLE = 8;
    private static final Duration FLIGHT_TIME = Duration.millis(380);
    private static final Duration HALF_FLIGHT_TIME = FLIGHT_TIME.divide(2);
    private static final double ENEMY_CARD_SCALE = EnemyDisplayController.CARD_H / CARD_HEIGHT;
    /** Delay between two cards when several cards are drawn at once. */
    private static final double STAGGER_MILLIS = 120;

    private final PlayerHandController handController;
    private final Pane layer = new Pane();
    private final Image backside = new Image(Objects.requireNonNull(
            getClass().getResourceAsStream("/htl/steyr/uno/img/Uno_Cards/backside.png")));
    private final List<Flight> flights = new ArrayList<>();
    private double lastStartMillis = Double.NEGATIVE_INFINITY;

    /** A card on its way; {@code ownCard} or {@code enemy} is set if it flies to that hand. */
    private record Flight(Node node, Animation animation, Card ownCard, EnemyDisplayController enemy,
                          Runnable onLanded) {
    }

    public CardAnimationController(StackPane root, PlayerHandController handController) {
        this.handController = handController;
        layer.setMouseTransparent(true);
        // The hand is moved to the front on every update; the view order keeps this layer above it.
        layer.setViewOrder(-1);
        root.getChildren().add(layer);
    }

    public boolean isRunning() {
        return !flights.isEmpty();
    }

    /**
     * Flies a card to the own hand and turns it face up on the way.
     *
     * @param onLanded adds the card to the hand
     */
    public void flyToOwnHand(Card card, Node drawPile, Runnable onLanded) {
        List<Card> cardsInFlight = flights.stream().map(Flight::ownCard).filter(Objects::nonNull).toList();
        Point2D target = handController.getFutureCardCenter(card, cardsInFlight);
        if (target == null) {
            onLanded.run();
            return;
        }

        ImageView face = createFace(backside);
        Node node = createFlyingCard(face, drawPile, drawPile.getScaleX());
        ParallelTransition animation = createFlight(node, target, 1);
        animation.getChildren().add(createFlip(face, handController.loadCardImage(card)));
        start(new Flight(node, animation, card, null, onLanded));
    }

    /** Flies a face-down card to an enemy, whose displayed card count grows once it arrives. */
    public void flyToEnemy(EnemyDisplayController enemy, Node drawPile) {
        Node node = createFlyingCard(createFace(backside), drawPile, drawPile.getScaleX());
        ParallelTransition animation = createFlight(node, centerInScene(enemy.getCardPane()), ENEMY_CARD_SCALE);
        start(new Flight(node, animation, null, enemy, () -> enemy.setCardCount(enemy.getCurrentCardCount() + 1)));
    }

    /**
     * Flies a card from the own hand to the discard pile. Must be called before the card is removed
     * from the hand, because the flight starts at its place there.
     *
     * @param onLanded puts the card on the discard pile
     */
    public void playFromOwnHand(Card card, Image front, Node discardPile, Runnable onLanded) {
        Node handCard = handController.getCardNode(card);
        if (handCard == null) {
            onLanded.run();
            return;
        }
        Node node = createFlyingCard(createFace(front), handCard, handCard.getScaleX());
        start(new Flight(node, createFlight(node, centerInScene(discardPile), 1), null, null, onLanded));
    }

    /**
     * Flies a card from an enemy to the discard pile and turns it face up on the way.
     *
     * @param onLanded puts the card on the discard pile
     */
    public void playFromEnemy(EnemyDisplayController enemy, Image front, Node discardPile, Runnable onLanded) {
        ImageView face = createFace(backside);
        Node node = createFlyingCard(face, enemy.getCardPane(), ENEMY_CARD_SCALE);
        ParallelTransition animation = createFlight(node, centerInScene(discardPile), 1);
        animation.getChildren().add(createFlip(face, front));
        start(new Flight(node, animation, null, null, onLanded));
    }

    public int countCardsFlyingTo(EnemyDisplayController enemy) {
        return (int) flights.stream().filter(flight -> flight.enemy() == enemy).count();
    }

    /** Lands all flying cards immediately. */
    public void finishAll() {
        for (Flight flight : List.copyOf(flights)) {
            flight.animation().stop();
            land(flight);
        }
    }

    private static ImageView createFace(Image image) {
        ImageView face = new ImageView(image);
        face.setFitWidth(CARD_WIDTH);
        face.setFitHeight(CARD_HEIGHT);
        UiStyleUtil.applyRoundedCardClip(face, CARD_WIDTH, CARD_HEIGHT, 18);
        return face;
    }

    private static Animation createFlip(ImageView face, Image front) {
        ScaleTransition fold = new ScaleTransition(HALF_FLIGHT_TIME, face);
        fold.setToX(0);
        fold.setInterpolator(Interpolator.EASE_IN);
        fold.setOnFinished(event -> face.setImage(front));
        ScaleTransition unfold = new ScaleTransition(HALF_FLIGHT_TIME, face);
        unfold.setFromX(0);
        unfold.setToX(1);
        unfold.setInterpolator(Interpolator.EASE_OUT);
        return new SequentialTransition(fold, unfold);
    }

    /**
     * Places a card exactly on its source, in the size it has there (piles and own cards are enlarged
     * while the mouse hovers over them, enemy cards are small). The face is wrapped so that flipping it (scaleX of the
     * face) does not collide with lifting the card (scale of the wrapper).
     */
    private Node createFlyingCard(ImageView face, Node source, double scale) {
        StackPane card = new StackPane(face);
        card.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        Point2D start = layer.sceneToLocal(centerInScene(source));
        card.setTranslateX(start.getX() - CARD_WIDTH / 2);
        card.setTranslateY(start.getY() - CARD_HEIGHT / 2);
        card.setScaleX(scale);
        card.setScaleY(scale);
        return card;
    }

    private ParallelTransition createFlight(Node card, Point2D targetInScene, double endScale) {
        Point2D target = layer.sceneToLocal(targetInScene);
        TranslateTransition move = new TranslateTransition(FLIGHT_TIME, card);
        move.setToX(target.getX() - CARD_WIDTH / 2);
        move.setToY(target.getY() - CARD_HEIGHT / 2);
        move.setInterpolator(Interpolator.EASE_OUT);

        ScaleTransition lift = new ScaleTransition(HALF_FLIGHT_TIME, card);
        lift.setToX(LIFT_SCALE);
        lift.setToY(LIFT_SCALE);
        ScaleTransition settle = new ScaleTransition(HALF_FLIGHT_TIME, card);
        settle.setFromX(LIFT_SCALE);
        settle.setFromY(LIFT_SCALE);
        settle.setToX(endScale);
        settle.setToY(endScale);

        RotateTransition tilt = new RotateTransition(HALF_FLIGHT_TIME, card);
        tilt.setToAngle(TILT_ANGLE);
        tilt.setAutoReverse(true);
        tilt.setCycleCount(2);

        return new ParallelTransition(move, new SequentialTransition(lift, settle), tilt);
    }

    private void start(Flight flight) {
        double now = System.nanoTime() / 1_000_000.0;
        lastStartMillis = Math.max(now, lastStartMillis + STAGGER_MILLIS);
        flight.animation().setDelay(Duration.millis(lastStartMillis - now));
        flight.animation().setOnFinished(event -> land(flight));

        flights.add(flight);
        // Cards still waiting on the pile lie below those that leave before them.
        layer.getChildren().addFirst(flight.node());
        flight.animation().play();
    }

    private void land(Flight flight) {
        flights.remove(flight);
        layer.getChildren().remove(flight.node());
        flight.onLanded().run();
    }

    private static Point2D centerInScene(Node node) {
        Bounds bounds = node.getLayoutBounds();
        return node.localToScene(bounds.getCenterX(), bounds.getCenterY());
    }
}
