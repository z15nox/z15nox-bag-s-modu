package com.z15nox.bagis;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Oyuncunun skininden eklemleri oynayan 3D kutu model çizer.
 * Her kutu yüzü, derinlik sırasına göre 2D bir paralelkenar olarak ekrana basılır.
 * Koordinatlar skin pikselidir: x sağa, y aşağı, z izleyiciye; (0,0,0) iki ayağın arası.
 */
final class Dancer {
    /** angle'lar radyan. yaw: kendi ekseninde dönüş, flip: takla, roll: yana yatış. */
    record Pose(float armLeft, float armRight, float legLeft, float legRight, float yaw, float flip, float roll) {}

    private record Face(float depth, float m00, float m01, float m10, float m11, float x, float y,
                        int u, int v, int w, int h, int color, int plain) {}

    private final Identifier skin; // null: skin bulunamadı, düz renkli kukla
    private final int armWidth;

    Dancer(Identifier skin, boolean slim) {
        this.skin = skin;
        this.armWidth = slim ? 3 : 4;
    }

    void draw(GuiGraphics g, Pose pose, float opacity) {
        List<Face> faces = new ArrayList<>();
        // Takla ve dönüş gövdenin ortası (y = -16) etrafında olur; kamera biraz yukarıdan bakar.
        Matrix4f root = new Matrix4f().translate(0, -16, 0).rotateX(-0.22f).rotateZ(pose.roll())
                .rotateY(pose.yaw()).rotateX(pose.flip()).translate(0, 16, 0);
        int a = armWidth;

        box(faces, joint(root, -2, -12, pose.legLeft(), 0), -2, 0, -2, 4, 12, 4, 0, 16, 0, 32, 0xFF30406A, opacity);
        box(faces, joint(root, 2, -12, pose.legRight(), 0), -2, 0, -2, 4, 12, 4, 16, 48, 0, 48, 0xFF30406A, opacity);
        box(faces, root, -4, -24, -2, 8, 12, 4, 16, 16, 16, 32, 0xFFB03A48, opacity);
        box(faces, joint(root, -4, -22, 0, pose.armLeft()), -a, -2, -2, a, 12, 4, 40, 16, 40, 32, 0xFFC89070, opacity);
        box(faces, joint(root, 4, -22, 0, -pose.armRight()), 0, -2, -2, a, 12, 4, 32, 48, 48, 48, 0xFFC89070, opacity);
        box(faces, root, -4, -32, -4, 8, 8, 8, 0, 0, 32, 0, 0xFFD8A888, opacity);

        faces.sort(Comparator.comparingDouble(Face::depth)); // uzaktakiler önce
        for (Face f : faces) {
            g.pose().pushMatrix();
            g.pose().mul(new Matrix3x2f(f.m00(), f.m01(), f.m10(), f.m11(), f.x(), f.y()));
            if (skin == null) g.fill(0, 0, f.w(), f.h(), f.plain());
            else g.blit(RenderPipelines.GUI_TEXTURED, skin, 0, 0, f.u(), f.v(), f.w(), f.h(), 64, 64, f.color());
            g.pose().popMatrix();
        }
    }

    private static Matrix4f joint(Matrix4f root, float x, float y, float forward, float side) {
        return new Matrix4f(root).translate(x, y, 0).rotateZ(side).rotateX(forward);
    }

    /** Skin yerleşimi: (u,v) taban katman, (overU,overV) biraz büyük çizilen üst katman. */
    private void box(List<Face> out, Matrix4f m, float x, float y, float z, int w, int h, int d,
                     int u, int v, int overU, int overV, int plain, float opacity) {
        layer(out, m, x, y, z, w, h, d, 0f, u, v, plain, opacity);
        if (skin != null) layer(out, m, x, y, z, w, h, d, 0.35f, overU, overV, plain, opacity);
    }

    private static void layer(List<Face> out, Matrix4f m, float x, float y, float z, int w, int h, int d, float grow,
                              int u, int v, int plain, float opacity) {
        float x0 = x - grow, y0 = y - grow, z0 = z - grow;
        float x1 = x + w + grow, y1 = y + h + grow, z1 = z + d + grow;
        float gw = x1 - x0, gh = y1 - y0, gd = z1 - z0;
        // ön, arka, iki yan, üst, alt
        face(out, m, x0, y0, z1, gw, 0, 0, 0, gh, 0, u + d, v + d, w, h, 1.00f, plain, opacity);
        face(out, m, x1, y0, z0, -gw, 0, 0, 0, gh, 0, u + d + w + d, v + d, w, h, 0.75f, plain, opacity);
        face(out, m, x0, y0, z0, 0, 0, gd, 0, gh, 0, u, v + d, d, h, 0.72f, plain, opacity);
        face(out, m, x1, y0, z1, 0, 0, -gd, 0, gh, 0, u + d + w, v + d, d, h, 0.62f, plain, opacity);
        face(out, m, x0, y0, z0, gw, 0, 0, 0, 0, gd, u + d, v, w, d, 1.00f, plain, opacity);
        face(out, m, x0, y1, z1, gw, 0, 0, 0, 0, -gd, u + d + w, v, w, d, 0.55f, plain, opacity);
    }

    /** o: yüzün sol üst köşesi, a: dokunun genişlik yönü, b: yükseklik yönü. */
    private static void face(List<Face> out, Matrix4f m, float ox, float oy, float oz,
                             float ax, float ay, float az, float bx, float by, float bz,
                             int u, int v, int w, int h, float light, int plain, float opacity) {
        Vector3f o = m.transformPosition(new Vector3f(ox, oy, oz));
        Vector3f a = m.transformPosition(new Vector3f(ox + ax, oy + ay, oz + az)).sub(o);
        Vector3f b = m.transformPosition(new Vector3f(ox + bx, oy + by, oz + bz)).sub(o);
        if (a.x * b.y - a.y * b.x <= 0.01f) return; // arkaya bakan yüz

        int alpha = (int) (Math.max(0f, Math.min(1f, opacity)) * 255) << 24;
        int shade = (int) (light * 255);
        int color = alpha | shade << 16 | shade << 8 | shade;
        int tinted = alpha
                | (int) ((plain >> 16 & 255) * light) << 16
                | (int) ((plain >> 8 & 255) * light) << 8
                | (int) ((plain & 255) * light);
        out.add(new Face(o.z + (a.z + b.z) / 2f, a.x / w, a.y / w, b.x / h, b.y / h, o.x, o.y,
                u, v, w, h, color, tinted));
    }
}
