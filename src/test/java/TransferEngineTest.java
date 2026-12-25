import com.smartstorage.core.*;
import java.util.*;

public class TransferEngineTest {
    record S(String id, int n) {}
    static final S EMPTY = new S("", 0);

    static final ItemOps<S> OPS = new ItemOps<>() {
        public S empty() { return EMPTY; }
        public boolean isEmpty(S s) { return s.n() <= 0; }
        public int count(S s) { return s.n(); }
        public int maxStack(S s) { return s.id().startsWith("tool") ? 1 : s.id().startsWith("pearl") ? 16 : 64; }
        public boolean same(S a, S b) { return a.id().equals(b.id()); }
        public S copy(S s, int n) { return new S(s.id(), n); }
    };

    static final class Box implements SlotStore<S> {
        final S[] slots;
        Box(int n) { slots = new S[n]; Arrays.fill(slots, EMPTY); }
        public int size() { return slots.length; }
        public S get(int i) { return slots[i]; }
        public void set(int i, S s) {
            if (s.n() > OPS.maxStack(s) && s.n() > 0) throw new AssertionError("pila excedida " + s);
            slots[i] = s;
        }
        public int limit(S s) { return 64; }
        public boolean canInsert(int i, S s) { return true; }
        public void changed() {}
    }

    static Map<String, Long> totals(List<Box> boxes) {
        Map<String, Long> m = new TreeMap<>();
        for (Box b : boxes) for (S s : b.slots) if (s.n() > 0) m.merge(s.id(), (long) s.n(), Long::sum);
        return m;
    }

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] args) {
        TransferEngine<S> engine = new TransferEngine<>(OPS);
        Random r = new Random(1);
        String[] ids = {"stone", "dirt", "iron", "pearl", "tool_a", "tool_b"};
        for (int round = 0; round < 3000; round++) {
            List<Box> all = new ArrayList<>();
            for (int b = 0; b < 4; b++) {
                Box box = new Box(1 + r.nextInt(9));
                for (int i = 0; i < box.size(); i++) if (r.nextBoolean()) {
                    String id = ids[r.nextInt(ids.length)];
                    box.slots[i] = new S(id, 1 + r.nextInt(OPS.maxStack(new S(id, 1))));
                }
                all.add(box);
            }
            Map<String, Long> before = totals(all);
            for (int op = 0; op < 20; op++) {
                Box from = all.get(r.nextInt(4));
                List<Box> to = new ArrayList<>(all);
                to.remove(from);
                String id = ids[r.nextInt(ids.length)];
                switch (r.nextInt(3)) {
                    case 0 -> engine.move(from, r.nextInt(from.size()), to, 1 + r.nextInt(70));
                    case 1 -> {
                        long max = 1 + r.nextInt(200);
                        long moved = engine.moveMatching(List.of(from), s -> s.id().equals(id), to, max);
                        check(moved <= max, "se movió más de lo pedido");
                    }
                    default -> engine.reorganize(all, Comparator.comparing(S::id));
                }
                check(before.equals(totals(all)), "duplicación o pérdida en la ronda " + round);
            }
        }
        Box full = new Box(1);
        full.slots[0] = new S("stone", 60);
        Box src = new Box(1);
        src.slots[0] = new S("stone", 10);
        check(engine.move(src, 0, List.of(full), 64) == 4 && src.slots[0].n() == 6, "inventario lleno");
        System.out.println("TransferEngine: 60000 operaciones aleatorias sin duplicar ni perder objetos. OK");
    }
}
