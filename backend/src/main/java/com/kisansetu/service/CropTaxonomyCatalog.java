package com.kisansetu.service;

import java.util.*;

/**
 * Standardized crop taxonomy covering Maharashtra AGMARKNET commodities
 * and DES / UPAg crop production statistics across all 7 categories,
 * while dynamically preserving any additional crops present in official sources.
 */
public final class CropTaxonomyCatalog {

    private CropTaxonomyCatalog() {}

    public static final class TaxonomyEntry {
        public final String standardizedName;
        public final String category;
        public final String scientificName;
        public final Integer durationDays;

        public TaxonomyEntry(String standardizedName, String category, String scientificName, Integer durationDays) {
            this.standardizedName = standardizedName;
            this.category = category;
            this.scientificName = scientificName;
            this.durationDays = durationDays;
        }
    }

    private static final Map<String, String> ALIASES = new LinkedHashMap<>();
    private static final Map<String, TaxonomyEntry> ENTRIES = new LinkedHashMap<>();

    static {
        // 1. Cereals and Millets
        register("Rice", "Cereals and Millets", "Oryza sativa", 125,
                "rice", "paddy", "paddy(dhan)(common)", "paddy(dhan)(basmati)", "paddy(fine/superfine/grade a)", "dhan", "paddy(dhan)");
        register("Wheat", "Cereals and Millets", "Triticum aestivum", 115, "wheat", "gehu", "wheat(husked)");
        register("Jowar", "Cereals and Millets", "Sorghum bicolor", 110, "jowar", "jowar(sorghum)", "sorghum", "kharif sorghum", "rabi sorghum");
        register("Bajra", "Cereals and Millets", "Pennisetum glaucum", 90, "bajra", "bajra(pearl millet/cumbu)", "pearl millet");
        register("Maize", "Cereals and Millets", "Zea mays", 105, "maize", "corn");
        register("Ragi", "Cereals and Millets", "Eleusine coracana", 115, "ragi", "ragi (finger millet)", "finger millet", "nachni");

        // 2. Pulses
        register("Tur / Arhar", "Pulses", "Cajanus cajan", 150,
                "arhar/tur", "arhar (tur/red gram)(whole)", "arhar(tur/red gram)(whole)", "tur", "arhar", "red gram", "pigeon pea", "tur / arhar");
        register("Gram", "Pulses", "Cicer arietinum", 110,
                "gram", "bengal gram(gram)(whole)", "bengal gram (gram)(whole)", "bengal gram", "chana", "chickpea", "kabuli chana");
        register("Moong", "Pulses", "Vigna radiata", 75, "moong", "green gram", "green gram (moong)(whole)", "moong(green gram)");
        register("Urad", "Pulses", "Vigna mungo", 80, "urad", "black gram", "black gram (urd beans)(whole)", "urad(black gram)");
        register("Masoor", "Pulses", "Lens culinaris", 110, "masoor", "lentil", "masur", "lentil (masur)(whole)");
        register("Moth", "Pulses", "Vigna aconitifolia", 75, "moth", "matki", "moth(matki)");
        register("Cowpea", "Pulses", "Vigna unguiculata", 80, "cowpea", "lobia", "chavali");

        // 3. Oilseeds
        register("Soybean", "Oilseeds", "Glycine max", 100, "soybean", "soyabean");
        register("Groundnut", "Oilseeds", "Arachis hypogaea", 110, "groundnut", "groundnut (split)", "groundnut pods");
        register("Sunflower", "Oilseeds", "Helianthus annuus", 95, "sunflower");
        register("Sesame", "Oilseeds", "Sesamum indicum", 90, "sesame", "sesamum", "sesamum(sesame,gingelly,til)", "til");
        register("Mustard", "Oilseeds", "Brassica juncea", 115, "mustard", "rapeseed &mustard");
        register("Safflower", "Oilseeds", "Carthamus tinctorius", 120, "safflower", "kardai");
        register("Nigerseed", "Oilseeds", "Guizotia abyssinica", 100, "nigerseed", "niger seed");

        // 4. Cash and Fibre Crops
        register("Cotton", "Cash and Fibre Crops", "Gossypium hirsutum", 160, "cotton", "cotton(lint)", "kapas");
        register("Sugarcane", "Cash and Fibre Crops", "Saccharum officinarum", 330, "sugarcane", "sugar cane");

        // 5. Vegetables
        register("Onion", "Vegetables", "Allium cepa", 120, "onion", "small onion");
        register("Onion Green", "Vegetables", "Allium fistulosum", 60, "onion green", "spring onion");
        register("Tomato", "Vegetables", "Solanum lycopersicum", 90, "tomato");
        register("Potato", "Vegetables", "Solanum tuberosum", 95, "potato");
        register("Brinjal", "Vegetables", "Solanum melongena", 110, "brinjal", "eggplant");
        register("Cabbage", "Vegetables", "Brassica oleracea var. capitata", 85, "cabbage");
        register("Cauliflower", "Vegetables", "Brassica oleracea var. botrytis", 90, "cauliflower");
        register("Okra", "Vegetables", "Abelmoschus esculentus", 65, "bhindi(ladies finger)", "ladies finger", "okra", "bhindi");
        register("Chili", "Vegetables", "Capsicum annuum", 130, "chili", "chilli", "green chilli", "chili red", "dry chillies", "chillies");
        register("Peas", "Vegetables", "Pisum sativum", 80, "peas(green)", "green peas", "peas wet");
        register("Bottle Gourd", "Vegetables", "Lagenaria siceraria", 70, "bottle gourd", "dudhi");
        register("Bitter Gourd", "Vegetables", "Momordica charantia", 75, "bitter gourd", "karela");
        register("Pumpkin", "Vegetables", "Cucurbita moschata", 100, "pumpkin");
        register("Carrot", "Vegetables", "Daucus carota", 85, "carrot");
        register("Beetroot", "Vegetables", "Beta vulgaris", 75, "beetroot");
        register("Methi", "Vegetables", "Trigonella foenum-graecum", 40, "methi(leaves)", "methi");
        register("Cluster Beans", "Vegetables", "Cyamopsis tetragonoloba", 75, "cluster beans", "gavar");
        register("Drumstick", "Vegetables", "Moringa oleifera", 180, "drumstick");

        // 6. Fruits
        register("Banana", "Fruits", "Musa acuminata", 300, "banana", "banana - green");
        register("Mango", "Fruits", "Mangifera indica", 150, "mango", "mango - raw");
        register("Grapes", "Fruits", "Vitis vinifera", 180, "grapes");
        register("Pomegranate", "Fruits", "Punica granatum", 180, "pomegranate", "anar");
        register("Orange", "Fruits", "Citrus reticulata", 240, "orange", "mousambi(sweet lime)");
        register("Sweet Lime", "Fruits", "Citrus limetta", 240, "sweet lime", "mousambi(sweet lime)", "mosambi");
        register("Guava", "Fruits", "Psidium guajava", 180, "guava");
        register("Papaya", "Fruits", "Carica papaya", 270, "papaya");
        register("Watermelon", "Fruits", "Citrullus lanatus", 85, "water melon", "watermelon");
        register("Lemon", "Fruits", "Citrus limon", 180, "lemon", "lime");
        register("Sapota", "Fruits", "Manilkara zapota", 240, "chikoos(sapota)", "sapota");

        // 7. Spices and Other Crops
        register("Turmeric", "Spices and Other Crops", "Curcuma longa", 240, "turmeric", "turmeric (raw)");
        register("Garlic", "Spices and Other Crops", "Allium sativum", 140, "garlic");
        register("Ginger", "Spices and Other Crops", "Zingiber officinale", 240, "ginger(green)", "ginger(dry)", "ginger");
        register("Coriander", "Spices and Other Crops", "Coriandrum sativum", 55, "coriander(leaves)", "corriander seed", "coriander");
        register("Tamarind", "Spices and Other Crops", "Tamarindus indica", 240, "tamarind fruit", "tamarind seed", "tamarind");
    }

    private static void register(String standardized, String category, String sciName, Integer durationDays, String... aliases) {
        TaxonomyEntry entry = new TaxonomyEntry(standardized, category, sciName, durationDays);
        ENTRIES.put(standardized.toLowerCase(), entry);
        ALIASES.put(standardized.toLowerCase(), standardized);
        if (aliases != null) {
            for (String a : aliases) {
                ALIASES.put(a.toLowerCase(), standardized);
            }
        }
    }

    public static String standardizeCropName(String raw) {
        if (raw == null) return "";
        String t = raw.trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) return "";
        String lower = t.toLowerCase();
        String mapped = ALIASES.get(lower);
        if (mapped != null) return mapped;
        if (lower.startsWith("paddy(") || lower.startsWith("rice(")) return "Rice";
        if (lower.contains("arhar") || lower.contains("tur/")) return "Tur / Arhar";
        if (lower.contains("bengal gram") || lower.equals("gram")) return "Gram";
        if (lower.contains("green gram") || lower.contains("moong")) return "Moong";
        if (lower.contains("black gram") || lower.contains("urd") || lower.contains("urad")) return "Urad";
        if (lower.contains("chilli") || lower.contains("chili")) return "Chili";
        if (lower.contains("soyabean") || lower.contains("soybean")) return "Soybean";
        if (lower.contains("groundnut")) return "Groundnut";
        if (lower.contains("mousambi") || lower.contains("sweet lime")) return "Sweet Lime";
        if (lower.contains("ginger")) return "Ginger";
        if (lower.contains("jowar") || lower.contains("sorghum")) return "Jowar";
        if (lower.contains("bajra")) return "Bajra";
        if (lower.contains("ragi")) return "Ragi";
        // Preserve dynamically encountered commodities cleanly in Title Case
        return toCleanTitleCase(t);
    }

    public static TaxonomyEntry resolveTaxonomy(String rawName) {
        String std = standardizeCropName(rawName);
        TaxonomyEntry known = ENTRIES.get(std.toLowerCase());
        if (known != null) return known;
        String inferredCategory = inferCategory(std);
        return new TaxonomyEntry(std, inferredCategory, null, null);
    }

    private static String inferCategory(String name) {
        String l = name.toLowerCase();
        if (l.contains("dal") || l.contains("gram") || l.contains("beans") || l.contains("pea")) return "Pulses";
        if (l.contains("seed") || l.contains("castor") || l.contains("linseed")) return "Oilseeds";
        if (l.contains("gourd") || l.contains("melon") || l.contains("spinach") || l.contains("palak") || l.contains("cucumber") || l.contains("pumpkin") || l.contains("radish") || l.contains("cabbage")) return "Vegetables";
        if (l.contains("apple") || l.contains("plum") || l.contains("grape") || l.contains("mango") || l.contains("ber") || l.contains("custard")) return "Fruits";
        if (l.contains("pepper") || l.contains("clove") || l.contains("cumin") || l.contains("ajwain") || l.contains("fennel")) return "Spices and Other Crops";
        return "Other Crops";
    }

    private static String toCleanTitleCase(String s) {
        String[] parts = s.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            if (p.length() == 1) {
                sb.append(p.toUpperCase());
            } else {
                sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
            }
        }
        return sb.toString();
    }
}

