package com.smartstorage.client.ui;

/** Desplazamiento suave en píxeles. */
final class Scroll {
    private double target;
    private double current;

    void wheel(double amount) {
        target -= amount * 24;
    }

    void reset() {
        target = 0;
        current = 0;
    }

    int update(int content, int viewport) {
        target = Math.max(0, Math.min(target, Math.max(0, content - viewport)));
        current += (target - current) * 0.35;
        if (Math.abs(target - current) < 0.5) current = target;
        return (int) Math.round(current);
    }
}
