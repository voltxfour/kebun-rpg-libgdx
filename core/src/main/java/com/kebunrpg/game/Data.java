package com.kebunrpg.game;

import java.util.LinkedHashMap;
import java.util.Map;

/** Semua barang, tanaman, musim, dan angka keseimbangan. */
final class Data {
    static final String[] CROPS = {"carrot","turnip","potato","strawberry","tomato","wheat","corn","pumpkin",
            "cabbage","onion","chili","eggplant","melon","rice"};
    static final String[] CROP_NAMES = {"Wortel","Lobak","Kentang","Stroberi","Tomat","Gandum","Jagung","Labu",
            "Kubis","Bawang","Cabai","Terong","Semangka","Padi"};
    static final int[] SEED_PRICE = {10,18,25,40,45,35,60,90,30,20,35,40,75,22};
    static final int[] SELL_PRICE = {22,45,60,115,120,95,200,340,70,48,100,110,260,52};
    static final int[] GROW_DAYS  = {1,2,2,3,3,3,4,5,2,2,3,3,4,2};
    /** Musim cocok (bit: 1 semi, 2 panas, 4 gugur, 8 dingin). */
    static final int[] SEASONS = {1|4, 4|8, 1|4, 1, 2, 2|4, 2, 4, 8|1, 1|8, 2, 2|4, 2, 1|2};

    static final String[] SEASON_NAMES = {"Semi","Panas","Gugur","Dingin"};
    static final int SEASON_DAYS = 30;
    static final String[] WEEKDAYS = {"Sen","Sel","Rab","Kam","Jum","Sab","Min"};
    static final String[] WEEKDAY_NAMES = {"Senin","Selasa","Rabu","Kamis","Jumat","Sabtu","Minggu"};
    static int season(int day) { return (day - 1) / SEASON_DAYS % 4; }
    static int dayOfSeason(int day) { return (day - 1) % SEASON_DAYS + 1; }
    static int weekday(int day) { return (day - 1) % 7; }
    static int year(int day) { return (day - 1) / (SEASON_DAYS * 4) + 1; }

    /** Festival: {musim, tanggal, nama, hadiah/efek, barang, jumlah, koin}. */
    static final String[][] FESTIVALS = {
            {"0","1","Tahun Baru","Warga memberi 200 koin.","","0","200"},
            {"0","23","Festival Bunga","Hadiah 3 benih stroberi.","seed_strawberry","3","0"},
            {"1","12","Pesta Laut","Hadiah 2 lele.","fish_lele","2","0"},
            {"1","24","Malam Kembang Api","Hadiah 1 Ramuan Untung.","potion_luck","1","0"},
            {"2","10","Festival Panen","Harga jual naik 50%.","","0","0"},
            {"2","13","Malam Purnama","Hadiah 2 Ramuan Mana.","potion_regen","2","0"},
            {"3","24","Malam Bintang","Hadiah 2 Sup Sayur.","soup","2","0"},
            {"3","30","Malam Akhir Tahun","Warga memberi 500 koin.","","0","500"},
    };
    static String[] festival(int day) {
        for (String[] f : FESTIVALS)
            if (Integer.parseInt(f[0]) == season(day) && Integer.parseInt(f[1]) == dayOfSeason(day)) return f;
        return null;
    }
    static boolean rainy(int day) { int d = dayOfSeason(day); return season(day) != 3 && (d == 4 || d == 11 || d == 18 || d == 26); }
    static boolean marketDay(int day) {
        int d = dayOfSeason(day);
        return d == 7 || d == 21 || (season(day) == 2 && d == 10);
    }
    static boolean blessDay(int day) { return dayOfSeason(day) == 15; }

    static final int SEED = 0, CROP = 1, FOOD = 2, DRINK = 3, POTION = 4, MATERIAL = 5;
    static final String[] CATEGORY = {"Benih","Hasil panen","Makanan","Minuman","Ramuan","Bahan"};

    static final String[] BUFFS = {"atk","def","spd","aspd","cspd","luck","regen"};
    static final String[] BUFF_NAMES = {"Serang+","Tahan+","Lari+","Tebas+","Rapal+","Untung+","Mana+"};
    static final int BUFF_SECONDS = 90;

    static final class Item {
        final String id, name, icon, desc;
        final int cat, buy, sell;
        int hp, mp, energy;
        String buff;
        Item(String id, String name, int cat, int buy, int sell, String icon, String desc) {
            this.id = id; this.name = name; this.cat = cat; this.buy = buy; this.sell = sell; this.icon = icon; this.desc = desc;
        }
        boolean usable() { return cat == FOOD || cat == DRINK || cat == POTION || hp > 0 || mp > 0 || energy > 0; }
    }

    static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private static Item add(String id, String name, int cat, int buy, int sell, String icon, String desc) {
        Item i = new Item(id, name, cat, buy, sell, icon, desc);
        ITEMS.put(id, i);
        return i;
    }
    private static void eat(Item i, int hp, int mp, int energy) { i.hp = hp; i.mp = mp; i.energy = energy; }
    private static void material(String id, String name, int sell, String desc) { add(id, name, MATERIAL, 0, sell, id, desc); }
    private static void potion(String id, String name, int buy, String buff, String desc) {
        add(id, name, POTION, buy, buy / 3, id, desc).buff = buff;
    }

    static {
        for (int i = 0; i < CROPS.length; i++) {
            add("seed_" + CROPS[i], "Benih " + CROP_NAMES[i], SEED, SEED_PRICE[i], SEED_PRICE[i] / 3, "seed_" + CROPS[i],
                    "Panen " + GROW_DAYS[i] + " hari. Musim: " + seasonsText(i));
            eat(add(CROPS[i], CROP_NAMES[i], CROP, 0, SELL_PRICE[i], "item_" + CROPS[i], "Bisa dimakan, dimasak, atau dijual."), 3, 0, 8);
        }
        eat(add("bread", "Roti", FOOD, 25, 8, "bread", "Energi +40"), 0, 0, 40);
        eat(add("apple", "Apel", FOOD, 15, 5, "apple", "HP +10, energi +15"), 10, 0, 15);
        eat(add("fried_rice", "Nasi Goreng", FOOD, 0, 90, "fried_rice", "HP +40, energi +70"), 40, 0, 70);
        eat(add("soup", "Sup Sayur", FOOD, 0, 150, "soup", "HP +60, MP +20, energi +60"), 60, 20, 60);
        eat(add("grilled_fish", "Ikan Bakar", FOOD, 0, 110, "grilled_fish", "HP +50, energi +50"), 50, 0, 50);
        eat(add("cheese", "Keju", FOOD, 0, 120, "cheese", "HP +30, energi +45"), 30, 0, 45);

        eat(add("water", "Air Minum", DRINK, 8, 2, "water", "Energi +12"), 0, 0, 12);
        eat(add("tea", "Teh Hangat", DRINK, 20, 6, "tea", "MP +25, energi +10"), 0, 25, 10);
        eat(add("juice", "Jus Wortel", DRINK, 0, 60, "juice", "HP +20, MP +20, energi +25"), 20, 20, 25);
        eat(add("melon_ice", "Es Semangka", DRINK, 0, 300, "melon_ice", "MP +60, energi +50"), 0, 60, 50);
        eat(add("milk", "Susu", DRINK, 0, 55, "milk", "HP +20, energi +25"), 20, 0, 25);

        eat(add("potion_hp", "Ramuan HP", POTION, 40, 13, "potion_hp", "HP +50"), 50, 0, 0);
        eat(add("potion_mp", "Ramuan MP", POTION, 45, 15, "potion_mp", "MP +50"), 0, 50, 0);
        potion("potion_atk", "Ramuan Serang", 90, "atk", "Serangan naik 50%, 90 detik");
        potion("potion_def", "Ramuan Tahan", 90, "def", "Luka berkurang 50%, 90 detik");
        potion("potion_spd", "Ramuan Lari", 70, "spd", "Jalan lebih cepat, 90 detik");
        potion("potion_aspd", "Ramuan Tebas", 90, "aspd", "Ayunan lebih cepat, 90 detik");
        potion("potion_cspd", "Ramuan Rapal", 90, "cspd", "Sihir lebih cepat, 90 detik");
        potion("potion_luck", "Ramuan Untung", 100, "luck", "Koin dan hasil tambang lebih banyak, 90 detik");
        potion("potion_regen", "Ramuan Mana", 80, "regen", "MP pulih jauh lebih cepat, 90 detik");

        material("wood", "Kayu", 6, "Dari pohon di Hutan (Kapak).");
        material("stone", "Batu", 8, "Dari Gua (Beliung).");
        material("ore_coal", "Arang", 15, "Gua lantai 1.");
        material("ore_copper", "Tembaga", 35, "Gua lantai 1.");
        material("ore_bronze", "Perunggu", 48, "Gua lantai 2.");
        material("ore_iron", "Besi", 60, "Gua lantai 2.");
        material("ore_silver", "Perak", 90, "Gua lantai 2.");
        material("ore_gold", "Emas", 130, "Gua lantai 3.");
        material("ore_crystal", "Kristal", 180, "Gua lantai 3.");
        material("ore_diamond", "Berlian", 400, "Gua lantai 3. Langka.");
        material("slime_gel", "Lendir", 12, "Dari slime.");
        material("bat_wing", "Sayap", 18, "Dari kelelawar.");
        material("egg", "Telur", 30, "Dari kandang ayam.");
        material("wool", "Wol", 80, "Dari domba di lumbung.");
        add("feed", "Pakan Ternak", MATERIAL, 8, 2, "feed", "Taruh di tempat pakan lumbung.");
        material("fish_mas", "Ikan Mas", 28, "Hasil mancing.");
        material("fish_lele", "Lele", 55, "Hasil mancing.");
        material("fish_emas", "Ikan Emas", 160, "Tangkapan langka.");
        eat(ITEMS.get("egg"), 5, 0, 10);
    }

    static String seasonsText(int crop) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 4; i++)
            if ((SEASONS[crop] & 1 << i) != 0) s.append(s.length() > 0 ? "/" : "").append(SEASON_NAMES[i]);
        return s.toString();
    }

    static Item item(String id) {
        Item i = ITEMS.get(id);
        return i != null ? i : new Item(id, id, MATERIAL, 0, 0, id, "");
    }
    static String name(String id) { return item(id).name; }
    static String icon(String id) { return item(id).icon; }
    static int sellPrice(String id) { return item(id).sell; }

    static int cropIndex(String id) {
        for (int i = 0; i < CROPS.length; i++) if (CROPS[i].equals(id)) return i;
        return -1;
    }

    /** Resep dapur: hasil, lalu pasangan bahan:jumlah. */
    static final String[][] RECIPES = {
            {"bread", "wheat:2"}, {"fried_rice", "rice:2", "egg:1"}, {"soup", "carrot:1", "potato:1", "cabbage:1"},
            {"grilled_fish", "fish_lele:1", "ore_coal:1"}, {"juice", "carrot:2"}, {"melon_ice", "melon:1"}, {"cheese", "milk:2"}};
}
