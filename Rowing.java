package ancientships;

/**
 * Stroke timing. Galleys were rowed at a steady cruising rhythm and the crew raised the stroke
 * rate for attack, so oars work whenever the ship is under way and faster while sprinting.
 */
final class Rowing {
    /** Ticks per full stroke: 30, about 43 and 25 strokes per minute. */
    static final int CRUISE_TICKS = 40, SPRINT_TICKS = 28, BACKING_TICKS = 48;
    private static final double START = 0.75; // blades level and raised, about to swing forward

    private double phase = START;

    /**
     * Advances one tick and returns the frame to show, or -1 for oars at rest.
     * Oars rest while coasting, braking, or when nobody is at the helm.
     */
    int tick(boolean forward, boolean backward, boolean turning, boolean brake, boolean sprint, double speed) {
        boolean ahead = forward && !backward && !brake && speed > 0.05;
        boolean astern = backward && !forward && !brake && speed < -0.05;
        boolean pivot = turning && !brake && !forward && !backward;
        if (!ahead && !astern && !pivot) {
            phase = START;
            return -1;
        }
        int frame = (int)Math.floor(phase*OarModel.FRAMES + 1e-9) % OarModel.FRAMES;
        // Backing water runs the same stroke in reverse.
        double step = astern ? -1.0/BACKING_TICKS : 1.0/(ahead && sprint ? SPRINT_TICKS : CRUISE_TICKS);
        phase = (phase + step + 1) % 1;
        return frame;
    }
}
