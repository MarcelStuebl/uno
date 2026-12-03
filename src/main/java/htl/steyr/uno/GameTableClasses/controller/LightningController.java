package htl.steyr.uno.GameTableClasses.controller;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.util.Duration;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Lets coloured lightning strike the table, with thunder. The effect never blocks the mouse.
 */
public final class LightningController {
    private static final int BOLT_SEGMENTS = 12;
    private static final int BRANCH_SEGMENTS = 5;
    private static final int BRANCHES = 4;
    private static final Duration IMPACT = Duration.millis(90);
    private static final Duration END = Duration.millis(650);

    /** Shared by all games, so the sound is loaded only once. */
    private static final LightningSound SOUND = new LightningSound();

    private final Pane layer = new Pane();

    public LightningController(StackPane root) {
        layer.setMouseTransparent(true);
        // Same level as the flying cards, above everything that is moved to the front.
        layer.setViewOrder(-1);
        root.getChildren().add(layer);
    }

    /**
     * Announces a strike, so that its thunder starts without delay.
     */
    public void prepare() {
        SOUND.prepare();
    }

    /**
     * Strikes the center of a node.
     *
     * @param cardColour red, yellow, green or blue
     */
    public void strike(Node target, String cardColour) {
        Color color = toLightningColor(cardColour);
        Bounds bounds = target.getLayoutBounds();
        Point2D impact = layer.sceneToLocal(target.localToScene(bounds.getCenterX(), bounds.getCenterY()));

        // The table has a padding, so the layer is smaller than the window.
        Bounds window = layer.sceneToLocal(
                new BoundingBox(0, 0, layer.getScene().getWidth(), layer.getScene().getHeight()));

        Group bolt = createBolt(window.getMinY(), impact, color);
        // Uncovering the bolt from top to bottom makes it shoot down.
        Rectangle reveal = new Rectangle(window.getMinX(), window.getMinY(), window.getWidth(), 0);
        bolt.setClip(reveal);

        Circle glow = new Circle(impact.getX(), impact.getY(), 220, new RadialGradient(0, 0, 0.5, 0.5, 0.5, true,
                CycleMethod.NO_CYCLE, new Stop(0, Color.WHITE), new Stop(0.25, color), new Stop(1, Color.TRANSPARENT)));
        Rectangle flash = new Rectangle(window.getMinX(), window.getMinY(), window.getWidth(), window.getHeight());
        flash.setFill(color);

        Group strike = new Group(flash, glow, bolt);
        strike.setManaged(false);
        layer.getChildren().add(strike);

        Timeline timeline = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(flash.opacityProperty(), 0),
                        new KeyValue(glow.opacityProperty(), 0),
                        new KeyValue(glow.scaleXProperty(), 0.3),
                        new KeyValue(glow.scaleYProperty(), 0.3)),
                new KeyFrame(IMPACT,
                        new KeyValue(reveal.heightProperty(), window.getHeight(), Interpolator.EASE_IN),
                        new KeyValue(flash.opacityProperty(), 0.25),
                        new KeyValue(glow.opacityProperty(), 0.95),
                        new KeyValue(bolt.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(170), new KeyValue(bolt.opacityProperty(), 0.4)),
                new KeyFrame(Duration.millis(240), new KeyValue(bolt.opacityProperty(), 1)),
                new KeyFrame(END,
                        new KeyValue(flash.opacityProperty(), 0),
                        new KeyValue(glow.opacityProperty(), 0),
                        new KeyValue(glow.scaleXProperty(), 1.2, Interpolator.EASE_OUT),
                        new KeyValue(glow.scaleYProperty(), 1.2, Interpolator.EASE_OUT),
                        new KeyValue(bolt.opacityProperty(), 0)));
        timeline.setOnFinished(event -> layer.getChildren().remove(strike));
        timeline.play();
        SOUND.play();
    }

    private static Color toLightningColor(String cardColour) {
        return switch (cardColour) {
            case "red" -> Color.web("#ff1744");
            case "yellow" -> Color.web("#ffd600");
            case "green" -> Color.web("#00e676");
            case "blue" -> Color.web("#2979ff");
            default -> throw new IllegalArgumentException("Unsupported card colour: " + cardColour);
        };
    }

    private static Group createBolt(double top, Point2D impact, Color color) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Group bolt = new Group();

        Point2D origin = new Point2D(impact.getX() + random.nextDouble(-160, 160), top - 20);
        Polyline trunk = createJaggedLine(origin, impact, BOLT_SEGMENTS, 28);
        addGlowingLine(bolt, trunk, color, 12);

        for (int i = 0; i < BRANCHES; i++) {
            int point = random.nextInt(2, BOLT_SEGMENTS - 2);
            Point2D start = new Point2D(trunk.getPoints().get(2 * point), trunk.getPoints().get(2 * point + 1));
            double side = i % 2 == 0 ? 1 : -1;
            Point2D end = start.add(side * random.nextDouble(70, 170), random.nextDouble(50, 120));
            addGlowingLine(bolt, createJaggedLine(start, end, BRANCH_SEGMENTS, 12), color, 5);
        }

        DropShadow glow = new DropShadow(45, color);
        glow.setSpread(0.45);
        bolt.setEffect(glow);
        return bolt;
    }

    private static Polyline createJaggedLine(Point2D start, Point2D end, int segments, double jitter) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Polyline line = new Polyline(start.getX(), start.getY());
        for (int i = 1; i < segments; i++) {
            Point2D point = start.interpolate(end, (double) i / segments);
            line.getPoints().addAll(point.getX() + random.nextDouble(-jitter, jitter),
                    point.getY() + random.nextDouble(-jitter / 3, jitter / 3));
        }
        line.getPoints().addAll(end.getX(), end.getY());
        return line;
    }

    /** Adds the line in its colour with a thin white core. */
    private static void addGlowingLine(Group bolt, Polyline line, Color color, double width) {
        Polyline core = new Polyline();
        core.getPoints().setAll(line.getPoints());
        style(line, color, width);
        style(core, Color.WHITE, width / 3);
        bolt.getChildren().addAll(line, core);
    }

    private static void style(Polyline line, Color color, double width) {
        line.setFill(null);
        line.setStroke(color);
        line.setStrokeWidth(width);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(StrokeLineJoin.ROUND);
    }
}
