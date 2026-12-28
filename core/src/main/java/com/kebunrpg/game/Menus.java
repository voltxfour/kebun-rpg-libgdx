package com.kebunrpg.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Isi semua menu: tas, peti, toko, pandai besi, dapur, kalender, dan lainnya. */
final class Menus {
    static List<String> list(String... s) {
        List<String> l = new ArrayList<>();
        for (String x : s) l.add(x);
        return l;
    }

    private static Ui.Cell itemCell(String id, int n) {
        Data.Item it = Data.item(id);
        return new Ui.Cell(id, it.icon, "" + n, it.name + "  (" + Data.CATEGORY[it.cat] + ")", it.desc);
    }

    // ------------------------------------------------------------ jeda & simpan
    static void pause(Game m) {
        m.save();
        m.ui.menu("Permainan dijeda", list("Hari " + m.day + " (" + Data.SEASON_NAMES[Data.season(m.day)] + ")   Misi "
                        + Math.min(m.quest + 1, 5) + "/5"),
                new Ui.Button("Lanjutkan", m.ui::close),
                new Ui.Button("Panduan", () -> guide(m)),
                new Ui.Button(m.muted ? "Suara: MATI" : "Suara: NYALA", () -> { m.muted = !m.muted; m.playMusic(); pause(m); }),
                new Ui.Button("Ke judul", () -> { m.save(); m.ui.openTitle(); }));
    }

    private static void guide(Game m) {
        m.ui.menu("Panduan", list("Tiap alat punya kegunaan sendiri. Pilih di bawah, tekan aksi.",
                "Ketuk tombol Benih dua kali untuk memilih jenis benih.",
                "Tambang di Gua (Beliung). Tebang pohon di Hutan (Kapak).",
                "Tongkat Sihir memakai MP. Joran: hadap air.",
                "Ketuk minimap untuk peta dunia. Kalender ada di rumah & lumbung."),
                new Ui.Button("Kembali", () -> pause(m)));
    }

    static void bed(Game m) {
        m.ui.menu("Kasur", list("Tidur sampai pagi? Progres disimpan."),
                new Ui.Button("Tidur", () -> m.sleep("Selamat pagi!", 100)), new Ui.Button("Nanti", m.ui::close));
    }

    static void book(Game m) {
        m.save();
        String path = m.g.backupPath();
        if (path != null)
            m.ui.menu("Buku Harian", list("Permainan disimpan.", "Cadangan: " + path), new Ui.Button("Tutup", m.ui::close));
        else
            m.ui.menu("Buku Harian", list("Permainan disimpan di dalam aplikasi.",
                            "Untuk cadangan di folder kebun, izinkan akses penyimpanan."),
                    new Ui.Button("Izinkan akses", () -> { m.g.askStorage(); m.ui.close(); }),
                    new Ui.Button("Tutup", m.ui::close));
    }

    static void calendar(Game m) { calendar(m, Data.season(m.day)); }

    private static void calendar(Game m, int shown) {
        final int yearStart = (Data.year(m.day) - 1) * Data.SEASON_DAYS * 4;
        m.ui.calendar("Kalender - Tahun " + Data.year(m.day), Data.SEASON_NAMES, shown,
                "Hari ini: " + Data.WEEKDAY_NAMES[Data.weekday(m.day)] + ", " + Data.dayOfSeason(m.day) + " " + Data.SEASON_NAMES[Data.season(m.day)] + ". Ketuk tanggal.",
                tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            int first = yearStart + tab * Data.SEASON_DAYS + 1;
            for (int i = 0; i < Data.weekday(first); i++) cells.add(null); // geser ke hari yang benar
            for (int d = 1; d <= Data.SEASON_DAYS; d++) {
                int day = first + d - 1;
                String[] f = Data.festival(day);
                String event = f != null ? f[2] + ": " + f[3] : Data.marketDay(day) ? "Pasar Panen: harga jual +50%"
                        : Data.blessDay(day) ? "Hari Berkah: kebun tersiram sendiri"
                        : Data.rainy(day) ? "Hujan: kebun tersiram sendiri" : "Hari biasa";
                String icon = f != null ? "heart" : Data.marketDay(day) ? "coin" : Data.blessDay(day) || Data.rainy(day) ? "water" : null;
                Ui.Cell c = new Ui.Cell("d" + d, icon, "" + d,
                        Data.WEEKDAY_NAMES[Data.weekday(day)] + ", " + d + " " + Data.SEASON_NAMES[tab], event);
                c.today = day == m.day;
                cells.add(c);
            }
            return cells;
        });
    }

    // ------------------------------------------------------------ tas & peti
    static void bag(Game m) {
        m.ui.grid("Tas", new String[] {"Semua", "Benih", "Hasil", "Konsumsi", "Ramuan", "Bahan"}, 0, null, tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            for (Map.Entry<String, Integer> e : m.bag.entrySet()) {
                String id = e.getKey();
                Data.Item it = Data.item(id);
                boolean show = tab == 0 || (tab == 1 && it.cat == Data.SEED) || (tab == 2 && it.cat == Data.CROP)
                        || (tab == 3 && (it.cat == Data.FOOD || it.cat == Data.DRINK)) || (tab == 4 && it.cat == Data.POTION)
                        || (tab == 5 && it.cat == Data.MATERIAL);
                if (!show) continue;
                Ui.Cell c = itemCell(id, e.getValue());
                if (it.cat == Data.SEED) c.act("Tanam ini", () -> { pickSeed(m, id); m.ui.close(); });
                if (it.usable()) c.act("Pakai", () -> m.use(id));
                c.act("Buang 1", () -> m.add(id, -1));
                c.act("Buang semua", () -> confirmDrop(m, id));
                cells.add(c);
            }
            m.ui.note("Isi tas " + m.bag.size() + "/" + m.bagSlots() + ". Peti penyimpanan ada di rumah.");
            return cells;
        });
    }

    private static void confirmDrop(Game m, String id) {
        m.ui.menu("Buang barang?", list("Buang semua " + Data.name(id) + " (" + m.count(id) + ")?"),
                new Ui.Button("Ya, buang", () -> { m.bag.remove(id); bag(m); }), new Ui.Button("Batal", () -> bag(m)));
    }

    static void chest(Game m) {
        m.ui.grid("Peti Penyimpanan", new String[] {"Tas -> simpan", "Isi peti -> ambil"}, 0, null, tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            Map<String, Integer> from = tab == 0 ? m.bag : m.chest;
            for (Map.Entry<String, Integer> e : from.entrySet()) {
                String id = e.getKey();
                String verb = tab == 0 ? "Simpan" : "Ambil";
                cells.add(itemCell(id, e.getValue())
                        .act(verb + " 1", () -> move(m, id, tab == 0, 1))
                        .act(verb + " semua", () -> move(m, id, tab == 0, Integer.MAX_VALUE)));
            }
            m.ui.note("Tas " + m.bag.size() + "/" + m.bagSlots() + "   Peti " + m.chest.size() + "/" + Game.CHEST_SLOTS);
            return cells;
        });
    }

    static void move(Game m, String id, boolean toChest, int n) {
        Map<String, Integer> from = toChest ? m.bag : m.chest, to = toChest ? m.chest : m.bag;
        Integer have = from.get(id);
        if (have == null) return;
        int cap = toChest ? Game.CHEST_SLOTS : m.bagSlots();
        if (!to.containsKey(id) && to.size() >= cap) { m.say(toChest ? "Peti penuh" : "Tas penuh"); return; }
        int amount = Math.min(n, have);
        Game.change(from, id, -amount);
        Game.change(to, id, amount);
    }

    static void seeds(Game m) {
        m.ui.grid("Pilih Benih", new String[] {""}, 0, "Beli benih lain di toko Desa.", tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            for (int i = 0; i < Data.CROPS.length; i++) {
                String id = "seed_" + Data.CROPS[i];
                if (m.count(id) > 0) cells.add(itemCell(id, m.count(id)).act("Pakai benih ini", () -> { pickSeed(m, id); m.ui.close(); }));
            }
            if (cells.isEmpty()) m.ui.note("Kamu tidak punya benih. Beli di toko Desa.");
            return cells;
        });
    }

    private static void pickSeed(Game m, String id) {
        int i = Data.cropIndex(id.substring(5));
        if (i < 0) return;
        m.seedSel = i;
        m.tool = Game.SEED;
        m.say("Benih " + Data.CROP_NAMES[i]);
    }

    static void quick(Game m, int category) {
        String name = Data.CATEGORY[category];
        m.ui.grid(name, new String[] {""}, 0, null, tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            for (Map.Entry<String, Integer> e : m.bag.entrySet()) {
                String id = e.getKey();
                if (Data.item(id).cat == category) cells.add(itemCell(id, e.getValue()).act("Pakai", () -> m.use(id)));
            }
            // hasil panen juga bisa dimakan
            if (category == Data.FOOD)
                for (Map.Entry<String, Integer> e : m.bag.entrySet()) {
                    String id = e.getKey();
                    Data.Item it = Data.item(id);
                    if (it.cat != Data.FOOD && it.cat != Data.DRINK && it.cat != Data.POTION && it.usable())
                        cells.add(itemCell(id, e.getValue()).act("Makan", () -> m.use(id)));
                }
            m.ui.note("HP " + (int) m.hp + "  MP " + (int) m.mp + "  Energi " + (int) m.energy
                    + (cells.isEmpty() ? "   (kosong: beli di toko / masak)" : ""));
            return cells;
        });
    }

    // ------------------------------------------------------------ toko
    private static boolean pay(Game m, int price) {
        if (m.gold < price) { m.say("Koin kurang"); m.ui.note("Koin kurang!"); return false; }
        m.gold -= price;
        m.sound("shop_buy");
        return true;
    }

    private static void buy(Game m, String id, int n) {
        if (!m.canHold(id)) { m.ui.note("Tas penuh!"); return; }
        if (pay(m, Data.item(id).buy * n)) { m.add(id, n); m.ui.note("Dibeli. Koin " + m.gold + ", punya " + m.count(id)); }
    }

    static void shop(Game m) {
        m.ui.grid("Toko", new String[] {"Benih", "Konsumsi", "Ramuan", "Ternak"}, 0, "Koin " + m.gold, tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            if (tab < 3) {
                for (Data.Item it : Data.ITEMS.values()) {
                    boolean show = it.buy > 0 && ((tab == 0 && it.cat == Data.SEED)
                            || (tab == 1 && (it.cat == Data.FOOD || it.cat == Data.DRINK)) || (tab == 2 && it.cat == Data.POTION));
                    if (!show) continue;
                    cells.add(new Ui.Cell(it.id, it.icon, "" + it.buy, it.name + " - " + it.buy + " koin", it.desc)
                            .act("Beli 1", () -> buy(m, it.id, 1)).act("Beli 5", () -> buy(m, it.id, 5)));
                }
            } else {
                Data.Item feed = Data.item("feed");
                cells.add(new Ui.Cell("feed", "feed", "" + feed.buy, "Pakan Ternak - " + feed.buy + " koin", feed.desc)
                        .act("Beli 1", () -> buy(m, "feed", 1)).act("Beli 10", () -> buy(m, "feed", 10)));
                animal(m, cells, "chicken_buy", "egg", "Ayam", 150, m.chickens, 4, m.coop, "Kandang Ayam", () -> m.chickens++);
                animal(m, cells, "cow_buy", "milk", "Sapi", 600, m.cows, 4, m.barn, "Lumbung", () -> m.cows++);
                animal(m, cells, "sheep_buy", "wool", "Domba", 500, m.sheep, 4, m.barn, "Lumbung", () -> m.sheep++);
            }
            return cells;
        });
    }

    private static void animal(Game m, List<Ui.Cell> cells, String key, String icon, String name, int price, int have, int max,
                               boolean ready, String building, Runnable give) {
        Ui.Cell c = new Ui.Cell(key, icon, have + "/" + max, name + " - " + price + " koin",
                ready ? "Sudah punya " + have + " dari " + max : "Bangun " + building + " dulu di Pandai Besi");
        if (ready && have < max) c.act("Beli", () -> { if (pay(m, price)) { give.run(); m.ui.note(name + " diantar ke kandang!"); m.save(); } });
        cells.add(c);
    }

    // ------------------------------------------------------------ jual
    private static int sellValue(Game m, String id, int n) {
        int v = Data.sellPrice(id) * n;
        return Data.marketDay(m.day) ? v * 3 / 2 : v;
    }

    private static void sellOne(Game m, String id, int n) {
        int amount = Math.min(n, m.count(id));
        if (amount <= 0) return;
        int v = sellValue(m, id, amount);
        m.add(id, -amount);
        m.gold += v;
        m.sound("coin");
        m.ui.note("+" + v + " koin (total " + m.gold + ")");
    }

    static void sell(Game m) {
        m.ui.grid("Kotak Jual", new String[] {""}, 0, Data.marketDay(m.day) ? "Pasar Panen! Harga +50%" : "Pilih barang yang mau dijual", tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            for (Map.Entry<String, Integer> e : m.bag.entrySet()) {
                String id = e.getKey();
                if (Data.sellPrice(id) <= 0) continue;
                cells.add(new Ui.Cell(id, Data.icon(id), "" + e.getValue(), Data.name(id) + " - " + sellValue(m, id, 1) + " koin/buah",
                        "Punya " + e.getValue() + ". Cek kebutuhan misimu dulu.")
                        .act("Jual 1", () -> sellOne(m, id, 1)).act("Jual semua", () -> sellOne(m, id, Integer.MAX_VALUE)));
            }
            return cells;
        });
    }

    // ------------------------------------------------------------ pandai besi & dapur
    private static boolean has(Game m, String[] needs) {
        for (String n : needs) {
            String[] a = n.split(":");
            if (m.count(a[0]) < Integer.parseInt(a[1])) return false;
        }
        return true;
    }

    private static String needText(Game m, String[] needs) {
        StringBuilder s = new StringBuilder();
        for (String n : needs) {
            String[] a = n.split(":");
            s.append(s.length() > 0 ? ", " : "").append(Data.name(a[0])).append(' ').append(m.count(a[0])).append('/').append(a[1]);
        }
        return s.toString();
    }

    private static void consume(Game m, String[] needs) {
        for (String n : needs) {
            String[] a = n.split(":");
            m.add(a[0], -Integer.parseInt(a[1]));
        }
    }

    private static void craft(Game m, List<Ui.Cell> cells, String key, String icon, String name, String use, int coins, Runnable done, String... needs) {
        cells.add(new Ui.Cell(key, icon, null, name + " - " + coins + " koin", use + " Butuh: " + needText(m, needs))
                .act("Buat", () -> {
                    if (m.gold < coins || !has(m, needs)) { m.ui.note("Bahan atau koin kurang (koin " + m.gold + ")"); return; }
                    m.gold -= coins;
                    consume(m, needs);
                    done.run();
                    m.sound("jingle_quest");
                    m.ui.note(name + " jadi!");
                    m.save();
                }));
    }

    static void smith(Game m) {
        m.ui.grid("Pandai Besi", new String[] {"Bangunan", "Alat", "Diri"}, 0, "Koin " + m.gold, tab -> {
            List<Ui.Cell> c = new ArrayList<>();
            if (tab == 0) {
                if (!m.coop) craft(m, c, "coop", "egg", "Kandang Ayam", "Di kebun.", 200, () -> m.coop = true, "wood:20", "stone:10");
            } else if (tab == 1) {
                if (m.sword == 0) craft(m, c, "sw1", "tool_sword_iron", "Pedang Besi", "Serangan naik.", 250, () -> m.sword = 1, "ore_iron:5", "wood:5");
                if (m.sword == 1) craft(m, c, "sw2", "tool_sword_gold", "Pedang Emas", "Serangan naik.", 700, () -> m.sword = 2, "ore_gold:5", "ore_crystal:2");
                if (m.staff < 2) craft(m, c, "staff", "tool_staff", "Tongkat +" + (m.staff + 1), "Sihir lebih kuat.", 300 * (m.staff + 1),
                        () -> m.staff++, "ore_crystal:" + (1 + m.staff * 2), "ore_silver:3");
                if (m.pickLevel < 2) craft(m, c, "pick", "tool_pickaxe", "Beliung +" + (m.pickLevel + 1), "Menambang lebih cepat.",
                        200 * (m.pickLevel + 1), () -> m.pickLevel++, m.pickLevel == 0 ? "ore_bronze:5" : "ore_silver:5", "wood:10");
                if (m.axeLevel < 2) craft(m, c, "axe", "tool_axe", "Kapak +" + (m.axeLevel + 1), "Menebang lebih cepat.",
                        200 * (m.axeLevel + 1), () -> m.axeLevel++, m.axeLevel == 0 ? "ore_bronze:5" : "ore_iron:5", "wood:10");
                if (!m.bigHoe) craft(m, c, "hoe", "tool_hoe", "Cangkul Lebar", "3 petak sekali cangkul.", 150, () -> m.bigHoe = true, "ore_copper:5", "wood:10");
                if (!m.bigCan) craft(m, c, "can", "tool_watering_can", "Siraman Lebar", "3 petak sekali siram.", 150, () -> m.bigCan = true, "ore_iron:3", "ore_copper:3");
            } else {
                if (m.hearts < 4) craft(m, c, "heart", "heart", "Jantung +25 HP", "HP maksimum naik.", 100 * (m.hearts + 1),
                        () -> { m.hearts++; m.maxHp += 25; m.hp = m.maxHp; }, "slime_gel:" + (6 + 2 * m.hearts), "bat_wing:" + (3 + m.hearts));
                if (!m.bigBag) craft(m, c, "bag", "btn_bag", "Tas Besar", "Tas jadi 36 slot.", 400, () -> m.bigBag = true, "wool:4", "ore_silver:2");
            }
            if (c.isEmpty()) m.ui.note("Semua di bagian ini sudah dibuat!");
            return c;
        });
    }

    static void kitchen(Game m) {
        m.ui.grid("Dapur", new String[] {""}, 0, "Pilih masakan", tab -> {
            List<Ui.Cell> cells = new ArrayList<>();
            for (String[] r : Data.RECIPES) {
                Data.Item it = Data.item(r[0]);
                String[] needs = new String[r.length - 1];
                System.arraycopy(r, 1, needs, 0, needs.length);
                cells.add(new Ui.Cell(it.id, it.icon, "" + m.count(it.id), it.name + ": " + it.desc, "Bahan: " + needText(m, needs))
                        .act("Masak", () -> {
                            if (!has(m, needs)) { m.ui.note("Bahan kurang"); return; }
                            if (!m.canHold(it.id)) { m.ui.note("Tas penuh!"); return; }
                            consume(m, needs);
                            m.add(it.id, 1);
                            m.sound("item_eat");
                            m.ui.note(it.name + " jadi!");
                        }));
            }
            return cells;
        });
    }

    // ------------------------------------------------------------ papan pesanan
    static void order(Game m) {
        if (m.orderDone == m.day) { m.ui.talk("Papan Pesanan", "Pesanan hari ini sudah selesai.", "Datang lagi besok!"); return; }
        String[] o = m.order();
        String id = o[0];
        int n = Integer.parseInt(o[1]), pay = Integer.parseInt(o[2]);
        m.ui.menu("Pesanan Hari " + m.day, list("Warga butuh " + n + " " + Data.name(id) + ".", "Upah " + pay + " koin. Punyamu: " + m.count(id)),
                new Ui.Button("Kirim", () -> {
                    if (m.take(id, n)) {
                        m.gold += pay; m.orderDone = m.day;
                        m.sound("coin");
                        m.ui.talk("Terkirim!", "Kamu menerima " + pay + " koin.");
                        m.save();
                    } else { m.say("Barangnya belum cukup"); m.ui.close(); }
                }),
                new Ui.Button("Nanti", m.ui::close));
    }
}
