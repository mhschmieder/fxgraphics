/*
 * MIT License
 *
 * Copyright (c) 2020, 2026 Mark Schmieder. All rights reserved.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 *
 * This file is part of the fxgraphics Library
 *
 * You should have received a copy of the MIT License along with the fxgraphics
 * Library. If not, see <https://opensource.org/licenses/MIT>.
 *
 * Project: https://github.com/mhschmieder/fxgraphics
 */
package com.mhschmieder.fxgraphics.input;

import com.mhschmieder.fxgraphics.render.HighlightUtilities;
import org.apache.commons.math3.util.FastMath;

import java.util.List;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeType;

/**
 * A stateful manager for drag-box handling via the mouse, now supporting both
 * rectangular and circular shapes. The origin (initial click) remains fixed
 * when resizing, and for circles it acts as the center.
 * <p>
 * As not all applications are in Cartesian Space (e.g., some are in world
 * coordinates, whose distances change with latitude), this class works strictly
 * in pixels, for now.
 * <p>
 * If we can find a good way to abstract the handling of application-local units
 * via an interface and/or method overrides, we will do so.
 */
public class DragBoxManager {

    /**
     * Drag Box Stroke Width, currently not settable by downstream clients.
     */
    public static final double DRAG_BOX_STROKE_WIDTH = 1.5d;

    /**
     * Cache the dash pattern to use for highlighting.
     */
    public static final List< Double > HIGHLIGHT_DASH_PATTERN
            = HighlightUtilities.getHighlightDashPattern( 1.25d );

    /**
     * Make a static array of primitive type double, from the dash pattern.
     */
    public static final double[] HIGHLIGHT_DASH_PATTERN_ARRAY;
    static {
        HIGHLIGHT_DASH_PATTERN_ARRAY
                = new double[ HIGHLIGHT_DASH_PATTERN.size() ];
        int dashIndex = 0;
        for ( final Double dash : HIGHLIGHT_DASH_PATTERN_ARRAY ) {
            HIGHLIGHT_DASH_PATTERN_ARRAY[ dashIndex ] = dash.doubleValue();
            dashIndex++;
        }
    }

    /**
     * Flag to keep track of whether we need to pre-process for drag operations.
     */
    public boolean dragPreprocess;

    /**
     * Flag to keep track of whether to show the Drag Box (i.e., is active).
     */
    public boolean dragBoxActive;

    /**
     * The origin of the Drag Box (initial click point).
     */
    public Point2D dragBoxOriginPixels;

    /**
     * Current Bounds (pixels) of the Drag Box, for efficient containment tests.
     */
    public Bounds dragBoxPixels;

    /**
     * Current Drag Shape type to use for representing the Drag Box.
     */
    private DragShape dragShape;

    /**
     * Visual representation of the Drag Box.
     */
    public Shape dragBoxShape;

    /**
     * Associated Group container for the Drag Box shape.
     */
    public Group dragBoxGroup;

    public DragBoxManager() {
        // Make the Drag Box Group container once only, to avoid edge cases.
        dragBoxGroup = new Group();

        // Reset the Drag Box to an uninitiated state.
        resetDragBox();
    }

    /**
     * Returns the drag shape to use for the Drag Box.
     *
     * @return the Drag Shape to use for the Drag Box
     */
    public final DragShape getDragShape() {
        return dragShape;
    }

    /**
     * Changes the drag shape to use for the Drag Box.
     *
     * @param shape the Drag Shape to use for the Drag Box
     */
    public final void setDragShape( final DragShape shape ) {
        dragShape = shape;
    }

    /**
     * Initializes the Drag Box based on a click point, Drag Shape and Color.
     * <p>
     * NOTE: This version requires that the Drag Box Shape has already been set,
     *  which means we can use its basic shape and color; just update location.
     * <p>
     * TODO: Switch to JavaFX gesture-based Drag Boxes from this old AWT way?
     *
     * @param clickPointPixels the current mouse click point, in pixels
     */
    public void initDragBox( final ClickLocation clickPointPixels ) {
        initDragBox(
                clickPointPixels,
                dragShape,
                ( Color ) dragBoxShape.getStroke() );
    }

    /**
     * Initializes the Drag Box based on a click point, Drag Shape and Color.
     * <p>
     * TODO: Switch to JavaFX gesture-based Drag Boxes from this old AWT way?
     *
     * @param clickPointPixels the current mouse click point, in pixels
     * @param shape            the Drag Shape to use for the Drag Box
     * @param mouseToolColor   color for the outline/fill of the Drag Box
     */
    public void initDragBox( final ClickLocation clickPointPixels,
                             final DragShape shape,
                             final Color mouseToolColor ) {
        final double xPixels = clickPointPixels.x;
        final double yPixels = clickPointPixels.y;

        dragBoxOriginPixels = new Point2D( xPixels, yPixels );
        dragBoxPixels = new BoundingBox(
                xPixels, yPixels, 0.0d, 0.0d );

        // Build initial Drag Box graphics at the new Drag Box origin.
        makeDragBoxGraphics( shape, mouseToolColor );

        // Show the Drag Box in the Scene Graph.
        dragBoxGroup.setVisible( true );

        dragBoxActive = true;
    }

    /**
     * Create (or replace) the visual shape for the Drag Box at the drag origin.
     *
     * @param shape          the Drag Shape to use for the Drag Box
     * @param mouseToolColor color for the outline/fill of the Drag Box
     */
    public void makeDragBoxGraphics( final DragShape shape,
                                     final Color mouseToolColor ) {
        // Reset the Drag Box to confidently start with a clean slate.
        resetDragBox();

        switch ( shape ) {
            case RECTANGLE -> dragBoxShape = makeRectangularDragBox();
            case CIRCLE -> dragBoxShape = makeCircularDragBox();
        }

        if ( dragBoxShape == null ) {
            return;
        }

        // Cache the new Drag Shape for reference on drag updates.
        setDragShape( shape );

        // Make the Rectangle associated with the Drag Box.
        // NOTE: This was the old way, before we supported two drag shapes.
        /*
        final double x = dragBoxPixels.getMinX();
        final double y = dragBoxPixels.getMinY();
        final double width = FastMath.abs(
                dragBoxPixels.getMaxX() - dragBoxPixels.getMinX() );
        final double height = FastMath.abs(
                dragBoxPixels.getMaxY() - dragBoxPixels.getMinY() );
        dragBoxShape = new Rectangle( x, y, width, height );
        */

        // Set all Mouse Tool graphics line strokes to an appropriate hue.
        dragBoxShape.setStroke( mouseToolColor );

        // Set to 15% opacity fill for the interior, so that the user can more
        // easily see what is selected by the Drag Box.
        final Color mouseToolFill = new Color( mouseToolColor.getRed(),
                                               mouseToolColor.getGreen(),
                                               mouseToolColor.getBlue(),
                                               0.15d );
        dragBoxShape.setFill( mouseToolFill );

        // TODO: Make the Drag Box stroke width settable by downstream clients?
        dragBoxShape.setStrokeWidth( DRAG_BOX_STROKE_WIDTH );

        // For simple line graphics that do not infer area closure, only the
        // centered stroke avoids effective doubling of intended stroke width.
        dragBoxShape.setStrokeType( StrokeType.CENTERED );

        // Butt-end caps improve perceived regularity of the highlight dash
        // pattern and also make it less likely that an empty gap will be the
        // final mark for a graphic and thus cause confusion over its extrusion.
        dragBoxShape.setStrokeLineCap( StrokeLineCap.BUTT );

        // Apply the highlighting pattern, as the Drag Box is always selected.
        HighlightUtilities.applyHighlight(
                dragBoxShape,
                true,
                HIGHLIGHT_DASH_PATTERN );

        // Add the new Drag Box Shape to the Scene Graph.
        dragBoxGroup.getChildren().add( dragBoxShape );
    }

    private Shape makeRectangularDragBox() {
        return new Rectangle(
                dragBoxOriginPixels.getX(),
                dragBoxOriginPixels.getY(),
                0.0d,
                0.0d );
    }

    private Shape makeCircularDragBox() {
        return new Circle(
                dragBoxOriginPixels.getX(),
                dragBoxOriginPixels.getY(),
                0.0d );
    }

    /**
     * Update the drag shape's size (and screen position) as the mouse moves.
     *
     * @param mouseLocationPixels current mouse coordinates
     */
    public void updateDragBoxSize( final ClickLocation mouseLocationPixels ) {
        // To simplify handling logic, first get the two reference points in
        // order from the perspective of screen coordinates (origin = left/top).
        Point2D firstGrabbedLoc = new Point2D(
                dragBoxOriginPixels.getX(),
                dragBoxOriginPixels.getY() );
        Point2D lastGrabbedLoc = new Point2D(
                mouseLocationPixels.x,
                mouseLocationPixels.y );

        if ( lastGrabbedLoc.getX() < firstGrabbedLoc.getX() ) {
            final Point2D newLastGrab = new Point2D(
                    firstGrabbedLoc.getX(),
                    lastGrabbedLoc.getY() );
            final Point2D newFirstGrab = new Point2D(
                    lastGrabbedLoc.getX(),
                    firstGrabbedLoc.getY() );
            lastGrabbedLoc = newLastGrab;
            firstGrabbedLoc = newFirstGrab;
        }
        if ( lastGrabbedLoc.getY() < firstGrabbedLoc.getY() ) {
            final Point2D newLastGrab = new Point2D(
                    lastGrabbedLoc.getX(),
                    firstGrabbedLoc.getY() );
            final Point2D newFirstGrab = new Point2D(
                    firstGrabbedLoc.getX(),
                    lastGrabbedLoc.getY() );
            lastGrabbedLoc = newLastGrab;
            firstGrabbedLoc = newFirstGrab;
        }

        // TODO: Test to see if the rectangle wraps around any known limits.
        // NOTE: We always assume the smallest of the two possible rectangles.
        final double dragWidthPixels
                = lastGrabbedLoc.getX() - firstGrabbedLoc.getX();
        final double dragHeightPixels
                = lastGrabbedLoc.getY() - firstGrabbedLoc.getY();

        switch ( dragShape ) {
            case RECTANGLE -> {
                dragBoxPixels = new BoundingBox(
                        firstGrabbedLoc.getX(),
                        firstGrabbedLoc.getY(),
                        dragWidthPixels,
                        dragHeightPixels );
            }
            case CIRCLE -> {
                final double radius = FastMath.hypot(
                        dragWidthPixels, dragHeightPixels );
                final double diameter = radius * 2.0d;
                final double x = dragBoxOriginPixels.getX() - radius;
                final double y = dragBoxOriginPixels.getY() - radius;
                dragBoxPixels = new BoundingBox( x, y, diameter, diameter );
            }
        }

        // Now update the visual element associated with the Drag Box.
        updateDragBoxGraphics();
    }

    /**
     * Refresh the visual shape based on the current bounds or radius.
     */
    public void updateDragBoxGraphics() {
        if ( ( dragBoxShape == null ) || ( dragBoxPixels == null ) ) {
            return;
        }

        // Update the dimensions of the Rectangle associated with the Drag Box.
        switch ( dragBoxShape ) {
            case final Rectangle rectangle -> {
                rectangle.setX( dragBoxPixels.getMinX() );
                rectangle.setY( dragBoxPixels.getMinY() );
                rectangle.setWidth( dragBoxPixels.getWidth() );
                rectangle.setHeight( dragBoxPixels.getHeight() );
            }
            case final Circle circle -> {
                circle.setCenterX( dragBoxOriginPixels.getX() );
                circle.setCenterY( dragBoxOriginPixels.getY() );
                circle.setRadius( 0.5d * dragBoxPixels.getWidth() );
            }
            default -> throw new IllegalStateException(
                    "Unexpected Drag Box Shape: " + dragBoxShape );
        }
    }

    /**
     * Reset the Drag Box to stop Drag Box tracking and to hide the shape.
     */
    public final void resetDragBox() {
        // Inform downstream clients to pre-process additional drag actions.
        dragPreprocess = true;

        // Disable the Drag Box until the next mouse pressed event reinitiates.
        dragBoxActive = false;

        // Avoid potential side effects of mixed state by minimizing Drag Box.
        dragBoxOriginPixels = new Point2D( 0.0d, 0.0d );
        dragBoxPixels = new BoundingBox(
                0.0d, 0.0d, 0.0d, 0.0d );

        // Reset the Drag Shape to the most common choice of Rectangle.
        dragShape = DragShape.RECTANGLE;

        // Hide the Drag Box Group until it is needed again.
        dragBoxGroup.setVisible( false );

        // Remove the current Drag Box Shape from the Scene Graph, if present.
        if ( dragBoxShape != null ) {
            dragBoxGroup.getChildren().remove( dragBoxShape );

            // To minimize chance of accidental rendition, nullify the shape.
            dragBoxShape = null;
        }
    }

    public boolean isDragBoxRenderable() {
        return dragBoxActive
               && ( dragBoxShape != null )
               && dragBoxGroup.isVisible()
               && dragBoxGroup.getChildren().contains( dragBoxShape );
    }
}
