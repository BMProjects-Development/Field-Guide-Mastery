package org.bmp.fieldguidemastery.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Orthographic picking in medal-local units; the plate occludes the head from behind. */
public final class MedalPicking {
    public static boolean head(float x, float y, float yaw, float pitch, boolean plant) {
        return head(x,y,yaw,pitch,0,plant);
    }
    public static boolean head(float x, float y, float yaw, float pitch, float roll, boolean plant) {
        var inverse = rotation(yaw, pitch, roll).invert();
        var origin = inverse.transformPosition(new Vector3f(x, y, 100));
        var direction = inverse.transformDirection(new Vector3f(0, 0, -1));
        float half = plant ? 6 : 5;
        float head = hit(origin, direction, -half, -2-half, 1.5f, half, -2+half, 11.5f);
        float plate = hit(origin, direction, -14, -14, -4.5f, 14, 14, .15f);
        return Float.isFinite(head) && head < plate;
    }
    public static boolean medal(float x, float y, float yaw, float pitch) {
        return medal(x,y,yaw,pitch,0);
    }
    public static boolean medal(float x, float y, float yaw, float pitch, float roll) {
        var inverse = rotation(yaw, pitch, roll).invert();
        return Float.isFinite(hit(inverse.transformPosition(new Vector3f(x,y,100)),
                inverse.transformDirection(new Vector3f(0,0,-1)), -16,-16,-4.5f,16,16,11.5f));
    }
    private static Matrix4f rotation(float yaw, float pitch, float roll) {
        return new Matrix4f().rotateX((float)Math.toRadians(pitch)).rotateY((float)Math.toRadians(yaw)).rotateZ((float)Math.toRadians(roll));
    }
    private static float hit(Vector3f origin, Vector3f direction, float x1,float y1,float z1,float x2,float y2,float z2) {
        float near = 0, far = Float.POSITIVE_INFINITY;
        for (int axis=0;axis<3;axis++) {
            float o=origin.get(axis), d=direction.get(axis);
            float low=axis==0?x1:axis==1?y1:z1, high=axis==0?x2:axis==1?y2:z2;
            if (Math.abs(d)<1e-6f) { if(o<low || o>high) return Float.POSITIVE_INFINITY; }
            else {
                float a=(low-o)/d, b=(high-o)/d;
                near=Math.max(near,Math.min(a,b)); far=Math.min(far,Math.max(a,b));
                if(near>far) return Float.POSITIVE_INFINITY;
            }
        }
        return near;
    }
    private MedalPicking() {}
}
