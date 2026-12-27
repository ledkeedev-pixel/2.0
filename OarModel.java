package ancientships;

import com.google.gson.*;
import java.util.*;

/**
 * Finds the rowing oars in a ship model and builds the resource-pack frames that animate them.
 * An oar is a chain of small cuboids stepping outward and down from one side of the hull, so
 * steering oars, ladders, rails and benches are never picked up.
 */
final class OarModel {
    static final int FRAMES = 16;
    /** Degrees each oar swings fore/aft, and raises/lowers, either side of its modeled pose. */
    private static final double SWEEP = 16, LIFT = 8;

    record Oar(List<JsonObject> parts, int side, double[] pivot) {}

    private record Box(JsonObject json, double inner, double outer, double y, double z) {}

    static List<Oar> find(JsonArray elements) {
        Map<String,List<Box>> groups = new LinkedHashMap<>();
        for (JsonElement value : elements) {
            JsonObject e = value.getAsJsonObject();
            if (e.has("ancientships_seat") || e.has("ancientships_ladder") || e.has("rotation")) continue;
            double[] a = vector(e, "from"), b = vector(e, "to");
            if (b[0]-a[0] > 1.6 || b[1]-a[1] > 1.2 || b[2]-a[2] > 1.0) continue;
            int side = a[0] > 8 ? 1 : b[0] < 8 ? -1 : 0;
            if (side == 0) continue;
            double z = (a[2]+b[2])/2;
            // Distances are measured outward from the centre line so both sides read alike.
            double inner = side > 0 ? a[0]-8 : 8-b[0], outer = side > 0 ? b[0]-8 : 8-a[0];
            groups.computeIfAbsent(side + ":" + Math.round(z*100), k -> new ArrayList<>())
                    .add(new Box(e, inner, outer, (a[1]+b[1])/2, z));
        }
        List<Oar> oars = new ArrayList<>();
        for (Map.Entry<String,List<Box>> group : groups.entrySet()) {
            List<Box> open = new ArrayList<>(group.getValue());
            open.sort(Comparator.comparingDouble(Box::inner));
            int side = group.getKey().startsWith("-") ? -1 : 1;
            while (!open.isEmpty()) {
                List<Box> chain = new ArrayList<>();
                chain.add(open.remove(0));
                for (Iterator<Box> it = open.iterator(); it.hasNext();) {
                    Box next = it.next(), last = chain.get(chain.size()-1);
                    if (Math.abs(next.inner()-last.outer()) < 0.05 && Math.abs(next.y()-last.y()) <= 0.8) {
                        chain.add(next);
                        it.remove();
                    }
                }
                Box first = chain.get(0), last = chain.get(chain.size()-1);
                if (chain.size() < 4 || last.outer()-first.inner() < 2.5 || first.y()-last.y() < 0.3) continue;
                oars.add(new Oar(chain.stream().map(Box::json).toList(), side,
                        new double[]{8 + side*first.inner(), first.y(), first.z()}));
            }
        }
        return oars;
    }

    /** The model without its oars. */
    static JsonObject hull(JsonObject model, List<Oar> oars) {
        Set<JsonElement> moving = Collections.newSetFromMap(new IdentityHashMap<>());
        oars.forEach(o -> moving.addAll(o.parts()));
        JsonArray kept = new JsonArray();
        for (JsonElement e : model.getAsJsonArray("elements")) if (!moving.contains(e)) kept.add(e);
        return withElements(model, kept);
    }

    /**
     * Only the oars. A negative frame is the resting (as modeled) pose. Frames 0..7 are the power
     * stroke (blade low, travelling aft); 8..15 are the recovery (blade raised, travelling forward).
     *
     * @param bow +1 when the ship's bow is toward model +Z, -1 when toward -Z
     */
    static JsonObject frame(JsonObject model, List<Oar> oars, int frame, int bow) {
        double angle = Math.PI*2*frame/FRAMES;
        double sweep = frame < 0 ? 0 : SWEEP*Math.cos(angle);
        double lift = frame < 0 ? 0 : -LIFT*Math.sin(angle);
        JsonArray moved = new JsonArray();
        for (Oar oar : oars) for (JsonObject part : oar.parts()) {
            JsonObject copy = part.deepCopy();
            if (frame >= 0) {
                JsonObject rotation = new JsonObject();
                JsonArray origin = new JsonArray();
                for (double v : oar.pivot()) origin.add(round(v));
                rotation.add("origin", origin);
                // Minecraft applies X, then Y, then Z, about the origin (the oarlock).
                rotation.addProperty("x", 0);
                rotation.addProperty("y", round(-oar.side()*bow*sweep));
                rotation.addProperty("z", round(oar.side()*lift));
                copy.add("rotation", rotation);
            }
            moved.add(copy);
        }
        return withElements(model, moved);
    }

    private static JsonObject withElements(JsonObject model, JsonArray elements) {
        JsonObject result = new JsonObject();
        for (Map.Entry<String,JsonElement> entry : model.entrySet())
            result.add(entry.getKey(), entry.getKey().equals("elements") ? elements : entry.getValue());
        return result;
    }

    private static double round(double v) { return Math.round(v*10000d)/10000d + 0.0; }

    private static double[] vector(JsonObject e, String key) {
        JsonArray a = e.getAsJsonArray(key);
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }
}
