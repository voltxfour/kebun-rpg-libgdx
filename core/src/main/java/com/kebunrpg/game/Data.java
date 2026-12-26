package com.kebunrpg.game;

/** Semua angka keseimbangan game ada di sini, gampang diubah. */
final class Data {
    static final String[] CROPS = {"carrot","turnip","potato","strawberry","tomato","wheat","corn","pumpkin"};
    static final String[] CROP_NAMES = {"Wortel","Lobak","Kentang","Stroberi","Tomat","Gandum","Jagung","Labu"};
    static final int[] SEED_PRICE = {10,18,25,40,45,35,60,90};
    static final int[] SELL_PRICE = {22,45,60,115,120,95,200,340};
    static final int[] GROW_DAYS  = {1,2,2,3,3,3,4,5};

    static String name(String id) {
        for (int i = 0; i < CROPS.length; i++) {
            if (id.equals(CROPS[i])) return CROP_NAMES[i];
            if (id.equals("seed_" + CROPS[i])) return "Benih " + CROP_NAMES[i];
        }
        switch (id) {
            case "potion_hp": return "Ramuan HP";
            case "bread": return "Roti";
            case "wood": return "Kayu";
            case "stone": return "Batu";
            case "ore_copper": return "Tembaga";
            case "ore_iron": return "Besi";
            case "ore_gold": return "Emas";
            case "slime_gel": return "Lendir";
            case "bat_wing": return "Sayap";
            default: return id;
        }
    }

    static int sellPrice(String id) {
        for (int i = 0; i < CROPS.length; i++) if (id.equals(CROPS[i])) return SELL_PRICE[i];
        switch (id) {
            case "wood": return 6;
            case "stone": return 8;
            case "slime_gel": return 12;
            case "bat_wing": return 18;
            case "ore_copper": return 35;
            case "ore_iron": return 60;
            case "ore_gold": return 130;
            default: return 0;
        }
    }

    static String icon(String id) {
        if (id.startsWith("seed_") || id.equals("potion_hp") || id.equals("bread") || id.equals("wood")
                || id.equals("stone") || id.equals("slime_gel") || id.equals("bat_wing")) return id;
        if (id.startsWith("ore_")) return id;
        return "item_" + id;
    }
}
