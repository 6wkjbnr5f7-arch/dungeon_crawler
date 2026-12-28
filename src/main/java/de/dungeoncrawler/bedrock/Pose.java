package de.dungeoncrawler.bedrock;

import org.joml.Matrix3f;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Lage eines Block-Displays in den Größen, die eine Bedrock-Animation kennt: Mittelpunkt und Kantenlängen in Blöcken,
 * Drehung als drei Winkel in Grad. Die Blickrichtung (yaw) steckt nicht darin, sie ist eine eigene Eigenschaft.
 *
 * Java dreht einen Würfel mit Rx(pitch) · L · S · R. Bedrock kennt nur Größe und danach die Drehung Rz · Ry · Rx in einem
 * um 180° gedrehten Koordinatensystem, in dem außerdem x- und y-Winkel ihr Vorzeichen wechseln.
 */
public record Pose(float tx, float ty, float tz, float sx, float sy, float sz, float rx, float ry, float rz) {

    /** @param last zuletzt gesendete Lage (oder null): von den gleichwertigen Winkeln werden die nächstliegenden gewählt */
    static Pose of(Vector3fc translation, Quaternionfc left, Vector3fc scale, Quaternionfc right, float pitch,
                   BlockTable.Entry box, Pose last) {
        Matrix3f m = new Matrix3f().rotateX((float) Math.toRadians(pitch));
        Vector3f center = m.transform(new Vector3f(translation));
        m.rotate(left).scale(scale.x(), scale.y(), scale.z()).rotate(right);
        center.add(m.transform(new Vector3f((box.x1() + box.x2()) / 2, (box.y1() + box.y2()) / 2, (box.z1() + box.z2()) / 2)));

        Vector3f x = m.getColumn(0, new Vector3f());
        Vector3f y = m.getColumn(1, new Vector3f());
        Vector3f z = m.getColumn(2, new Vector3f());
        float lx = x.length(), ly = y.length(), lz = z.length();
        orthonormalize(x, y, z, lx, ly, lz);

        // B = F · W · F mit F = diag(-1, 1, -1); benötigte Einträge B[Zeile][Spalte]
        double b00 = x.x, b10 = -x.y, b20 = x.z, b21 = -y.z, b22 = z.z, b01 = -y.x, b11 = y.y;
        double b = Math.asin(Math.max(-1, Math.min(1, -b20)));
        double a, c;
        if (Math.abs(b20) < 0.999999) {
            a = Math.atan2(b21, b22);
            c = Math.atan2(b10, b00);
        } else { // Drehung um y bei 90°: a und c sind nicht mehr unabhängig
            a = 0;
            c = Math.atan2(-b01, b11);
        }
        float rx = (float) -Math.toDegrees(a), ry = (float) -Math.toDegrees(b), rz = (float) Math.toDegrees(c);
        if (last != null) {
            float rx2 = wrap(rx + 180), ry2 = wrap(180 - ry), rz2 = wrap(rz + 180);
            if (distance(last, rx2, ry2, rz2) < distance(last, rx, ry, rz)) {
                rx = rx2;
                ry = ry2;
                rz = rz2;
            }
        }
        return new Pose(center.x, center.y, center.z,
                lx * (box.x2() - box.x1()), ly * (box.y2() - box.y1()), lz * (box.z2() - box.z1()), wrap(rx), wrap(ry), wrap(rz));
    }

    /** Macht aus den drei Spalten eine reine Drehung, auch wenn eine Kante (fast) keine Länge hat. */
    private static void orthonormalize(Vector3f x, Vector3f y, Vector3f z, float lx, float ly, float lz) {
        float min = 1e-5f;
        boolean hx = lx > min, hy = ly > min, hz = lz > min;
        if (hx) x.div(lx);
        if (hy) y.div(ly);
        if (hz) z.div(lz);
        int known = (hx ? 1 : 0) + (hy ? 1 : 0) + (hz ? 1 : 0);
        if (known < 2) {
            if (hx) perpendicular(x, y);
            else if (hy) perpendicular(y, z);
            else if (hz) perpendicular(z, x);
            else {
                x.set(1, 0, 0);
                y.set(0, 1, 0);
            }
            if (hy && !hx) hz = true; // y und z sind jetzt bekannt
            else if (hz && !hx) hx = true; // z und x sind jetzt bekannt
            else hx = hy = true;
        }
        if (hx && hy) x.cross(y, z).normalize();       // rechtshändig, Spiegelungen fallen beim Würfel nicht auf
        else if (hy && hz) y.cross(z, x).normalize();
        else z.cross(x, y).normalize();
    }

    private static void perpendicular(Vector3f v, Vector3f out) {
        if (Math.abs(v.y) < 0.9f) out.set(0, 1, 0);
        else out.set(1, 0, 0);
        v.cross(out, out).normalize();
    }

    private static float distance(Pose p, float rx, float ry, float rz) {
        return Math.abs(wrap(rx - p.rx)) + Math.abs(wrap(ry - p.ry)) + Math.abs(wrap(rz - p.rz));
    }

    /** Winkel auf -180 bis 180 Grad bringen. */
    static float wrap(float deg) {
        float d = deg % 360;
        if (d > 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }
}
