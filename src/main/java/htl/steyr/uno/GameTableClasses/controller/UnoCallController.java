package htl.steyr.uno.GameTableClasses.controller;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Announces with a three-dimensional pop-up who said UNO. The pop-up never blocks the mouse.
 */
public final class UnoCallController {
    private static final String CALL = "UNO!";
    private static final List<Color> COLORS = List.of(
            Color.web("#ff3b30"), Color.web("#ffcc00"), Color.web("#34c759"), Color.web("#2f8bff"));
    private static final Font CALL_FONT = Font.font("Arial Black", FontWeight.BLACK, 130);
    private static final double NAME_SIZE = 42;
    private static final double MAX_NAME_WIDTH = 620;
    private static final int RAYS = 14;
    private static final int CONFETTI = 60;
    private static final double LEAVE_MILLIS = 1900;
    private static final double END_MILLIS = 2200;

    private final Pane layer = new Pane();

    public UnoCallController(StackPane root) {
        layer.setMouseTransparent(true);
        // Above everything that is moved to the front, like the flying cards.
        layer.setViewOrder(-1);
        root.getChildren().add(layer);
    }

    public void show(String username) {
        // Positions are relative to the center of the pop-up, which lies between the enemy and the piles.
        Bounds window = layer.sceneToLocal(
                new BoundingBox(0, 0, layer.getScene().getWidth(), layer.getScene().getHeight()));
        Group popup = new Group();
        popup.setManaged(false);
        popup.setLayoutX(window.getCenterX());
        popup.setLayoutY(window.getMinY() + window.getHeight() * 0.3);

        Timeline timeline = new Timeline();
        addBackground(popup, timeline);
        addConfetti(popup, timeline);
        addText(popup, timeline, username);

        addFrame(timeline, LEAVE_MILLIS, new KeyValue(popup.opacityProperty(), 1),
                new KeyValue(popup.scaleXProperty(), 1), new KeyValue(popup.scaleYProperty(), 1));
        addFrame(timeline, END_MILLIS, new KeyValue(popup.opacityProperty(), 0),
                new KeyValue(popup.scaleXProperty(), 1.3), new KeyValue(popup.scaleYProperty(), 1.3));
        timeline.setOnFinished(event -> layer.getChildren().remove(popup));

        // A new call replaces the one that is still visible.
        layer.getChildren().setAll(popup);
        timeline.play();
    }

    /** Dark glow for readability, rotating rays and a shock wave. */
    private static void addBackground(Group popup, Timeline timeline) {
        Circle shade = new Circle(330, new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0.3, Color.rgb(0, 0, 0, 0.92)), new Stop(0.6, Color.rgb(0, 0, 0, 0.35)),
                new Stop(1, Color.TRANSPARENT)));

        Group rays = new Group();
        for (int i = 0; i < RAYS; i++) {
            Polygon ray = new Polygon(0, 0, -34, -330, 34, -330);
            ray.setFill(new RadialGradient(0, 0, 0, 0, 330, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.rgb(255, 235, 130, 0.65)), new Stop(1, Color.TRANSPARENT)));
            ray.getTransforms().add(new Rotate(i * 360.0 / RAYS));
            rays.getChildren().add(ray);
        }

        Circle wave = new Circle(40, Color.TRANSPARENT);
        wave.setStroke(Color.WHITE);
        wave.setStrokeWidth(16);

        popup.getChildren().addAll(shade, rays, wave);
        addFrame(timeline, 0, new KeyValue(shade.opacityProperty(), 0),
                new KeyValue(rays.scaleXProperty(), 0), new KeyValue(rays.scaleYProperty(), 0));
        addFrame(timeline, 350, new KeyValue(shade.opacityProperty(), 1),
                new KeyValue(rays.scaleXProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(rays.scaleYProperty(), 1, Interpolator.EASE_OUT));
        addFrame(timeline, 650, new KeyValue(wave.radiusProperty(), 420, Interpolator.EASE_OUT),
                new KeyValue(wave.strokeWidthProperty(), 1), new KeyValue(wave.opacityProperty(), 0));
        addFrame(timeline, END_MILLIS, new KeyValue(rays.rotateProperty(), 70));
    }

    private static void addConfetti(Group popup, Timeline timeline) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < CONFETTI; i++) {
            Rectangle piece = new Rectangle(-6, -4, 12, 8);
            piece.setFill(COLORS.get(i % COLORS.size()));
            double angle = random.nextDouble(2 * Math.PI);
            double distance = random.nextDouble(180, 460);
            double x = Math.cos(angle) * distance;
            double y = Math.sin(angle) * distance * 0.6;

            popup.getChildren().add(piece);
            addFrame(timeline, 0, new KeyValue(piece.translateXProperty(), 0),
                    new KeyValue(piece.translateYProperty(), 0), new KeyValue(piece.opacityProperty(), 1));
            addFrame(timeline, 900, new KeyValue(piece.translateXProperty(), x, Interpolator.EASE_OUT),
                    new KeyValue(piece.translateYProperty(), y, Interpolator.EASE_OUT),
                    new KeyValue(piece.opacityProperty(), 1));
            // The pieces fall down while they fade out.
            addFrame(timeline, LEAVE_MILLIS, new KeyValue(piece.translateYProperty(), y + 130, Interpolator.EASE_IN),
                    new KeyValue(piece.rotateProperty(), random.nextDouble(-720, 720)),
                    new KeyValue(piece.opacityProperty(), 0));
        }
    }

    private static void addText(Group popup, Timeline timeline, String username) {
        // Swinging the depth from one side to the other makes the letters look like turning solids.
        DoubleProperty turn = new SimpleDoubleProperty(-1.6);
        addFrame(timeline, 700, new KeyValue(turn, 1.4, Interpolator.EASE_BOTH));
        addFrame(timeline, 1400, new KeyValue(turn, -1.1, Interpolator.EASE_BOTH));
        addFrame(timeline, END_MILLIS, new KeyValue(turn, 0.8, Interpolator.EASE_BOTH));

        String nameText = username + " sagt";
        double nameWidth = measure(nameText, nameFont(NAME_SIZE));
        Font nameFont = nameFont(NAME_SIZE * Math.min(1, MAX_NAME_WIDTH / nameWidth));
        Node name = createSolidText(nameText, nameFont, Color.WHITE, 5, turn);
        name.setLayoutX(-measure(nameText, nameFont) / 2);
        name.setLayoutY(-85);
        popup.getChildren().add(name);
        addPopIn(timeline, name, 0);

        double x = -measure(CALL, CALL_FONT) / 2;
        for (int i = 0; i < CALL.length(); i++) {
            String letter = CALL.substring(i, i + 1);
            Node solid = createSolidText(letter, CALL_FONT, COLORS.get(i), 14, turn);
            solid.setLayoutX(x);
            solid.setLayoutY(15);
            x += measure(letter, CALL_FONT);
            popup.getChildren().add(solid);
            addPopIn(timeline, solid, 80 + i * 80);
        }
    }

    private static void addPopIn(Timeline timeline, Node node, double startMillis) {
        node.setScaleX(0);
        node.setScaleY(0);
        addFrame(timeline, startMillis, new KeyValue(node.scaleXProperty(), 0), new KeyValue(node.scaleYProperty(), 0));
        addFrame(timeline, startMillis + 200, new KeyValue(node.scaleXProperty(), 1.35, Interpolator.EASE_OUT),
                new KeyValue(node.scaleYProperty(), 1.35, Interpolator.EASE_OUT));
        addFrame(timeline, startMillis + 340, new KeyValue(node.scaleXProperty(), 1, Interpolator.EASE_BOTH),
                new KeyValue(node.scaleYProperty(), 1, Interpolator.EASE_BOTH));
    }

    /** Stacks darker copies of the text behind its front to give it depth. */
    private static Group createSolidText(String content, Font font, Color color, int depth, DoubleProperty turn) {
        Group solid = new Group();
        for (int i = depth; i >= 0; i--) {
            Text slice = new Text(content);
            slice.setFont(font);
            slice.setTextOrigin(VPos.CENTER);
            slice.setTranslateY(i);
            slice.translateXProperty().bind(turn.multiply(i));
            slice.setFill(color.deriveColor(0, 1, 0.45, 1));
            if (i == 0) {
                slice.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0.2, color.interpolate(Color.WHITE, 0.55)), new Stop(0.6, color)));
                slice.setStroke(Color.WHITE);
                slice.setStrokeWidth(font.getSize() / 45);
            }
            solid.getChildren().add(slice);
        }
        return solid;
    }

    private static Font nameFont(double size) {
        return Font.font("Arial Black", FontWeight.BLACK, size);
    }

    private static double measure(String content, Font font) {
        Text text = new Text(content);
        text.setFont(font);
        return text.getLayoutBounds().getWidth();
    }

    private static void addFrame(Timeline timeline, double millis, KeyValue... values) {
        timeline.getKeyFrames().add(new KeyFrame(Duration.millis(millis), values));
    }
}
