package com.kisansetu.service;

import java.util.*;

/**
 * Single source of truth for all 36 officially recognized districts of Maharashtra,
 * verified revenue talukas, district centers, annual rainfall baselines, and spelling/alias normalization.
 * Coordinates & talukas represent verified official administrative centers only (no fabricated points).
 */
public final class MaharashtraGeoCatalog {

    private MaharashtraGeoCatalog() {}

    public static class DistrictInfo {
        public final String canonicalName;
        public final String displayName;
        public final String code;
        public final double lat;
        public final double lon;
        public final double annualRainfallMm;
        public final List<String> talukas;

        public DistrictInfo(String canonicalName, String displayName, String code,
                            double lat, double lon, double annualRainfallMm, List<String> talukas) {
            this.canonicalName = canonicalName;
            this.displayName = displayName;
            this.code = code;
            this.lat = lat;
            this.lon = lon;
            this.annualRainfallMm = annualRainfallMm;
            this.talukas = talukas;
        }
    }

    private static final Map<String, DistrictInfo> DISTRICTS = new LinkedHashMap<>();
    private static final Map<String, String> ALIAS_MAP = new HashMap<>();

    static {
        add("Ahmednagar", "Ahmednagar (Ahilyanagar)", "MH-16", 19.0948, 74.7480, 560.0,
                "Ahmednagar", "Akole", "Jamkhed", "Karjat", "Kopargaon", "Nevasa", "Parner",
                "Pathardi", "Rahata", "Rahuri", "Sangamner", "Shevgaon", "Shrigonda", "Shrirampur");
        add("Akola", "Akola", "MH-30", 20.7002, 77.0082, 810.0,
                "Akola", "Akot", "Balapur", "Barshitakli", "Murtizapur", "Patur", "Telhara");
        add("Amravati", "Amravati", "MH-27", 20.9320, 77.7523, 870.0,
                "Achalpur", "Amravati", "Anjangaon Surji", "Bhatkuli", "Chandur Bazar", "Chandur Railway",
                "Chikhaldara", "Daryapur", "Dhamangaon Railway", "Dharni", "Morshi", "Nandgaon Khandeshwar", "Teosa", "Warud");
        add("Aurangabad", "Aurangabad (Chhatrapati Sambhajinagar)", "MH-20", 19.8762, 75.3433, 730.0,
                "Aurangabad", "Gangapur", "Kannad", "Khuldabad", "Paithan", "Phulambri", "Sillod", "Soegaon", "Vaijapur");
        add("Beed", "Beed", "MH-23", 18.9891, 75.7601, 680.0,
                "Ambajogai", "Ashti", "Beed", "Dharur", "Georai", "Kaij", "Majalgaon", "Parli", "Patoda", "Shirur Kasar", "Wadwani");
        add("Bhandara", "Bhandara", "MH-36", 21.1777, 79.6570, 1320.0,
                "Bhandara", "Lakhandur", "Lakhani", "Mohadi", "Pauni", "Sakoli", "Tumsar");
        add("Buldhana", "Buldhana", "MH-28", 20.5292, 76.1842, 760.0,
                "Buldhana", "Chikhli", "Deulgaon Raja", "Jalgaon Jamod", "Khamgaon", "Lonar",
                "Malkapur", "Mehkar", "Motala", "Nandura", "Sangrampur", "Shegaon", "Sindkhed Raja");
        add("Chandrapur", "Chandrapur", "MH-34", 19.9615, 79.2961, 1250.0,
                "Ballarpur", "Bhadravati", "Brahmapuri", "Chandrapur", "Chimur", "Gondpipri", "Jiwati",
                "Korpana", "Mul", "Nagbhid", "Pombhurna", "Rajura", "Saoli", "Sindewahi", "Warora");
        add("Dhule", "Dhule", "MH-18", 20.9042, 74.7749, 610.0,
                "Dhule", "Sakri", "Shirpur", "Sindkheda");
        add("Gadchiroli", "Gadchiroli", "MH-33", 20.1849, 80.0030, 1480.0,
                "Aheri", "Armori", "Bhamragad", "Chamorshi", "Desaiganj", "Dhanora", "Etapalli",
                "Gadchiroli", "Korchi", "Kurkheda", "Mulchera", "Sironcha");
        add("Gondia", "Gondia", "MH-35", 21.4624, 80.2210, 1400.0,
                "Amgaon", "Arjuni Morgaon", "Deori", "Gondia", "Goregaon", "Sadak Arjuni", "Salekasa", "Tirora");
        add("Hingoli", "Hingoli", "MH-38", 19.7174, 77.1494, 890.0,
                "Aundha Nagnath", "Basmath", "Hingoli", "Kalamnuri", "Sengaon");
        add("Jalgaon", "Jalgaon", "MH-19", 21.0077, 75.5626, 750.0,
                "Amalner", "Bhadgaon", "Bhusawal", "Bodwad", "Chalisgaon", "Chopda", "Dharangaon",
                "Erandol", "Jalgaon", "Jamner", "Muktainagar", "Pachora", "Parola", "Raver", "Yawal");
        add("Jalna", "Jalna", "MH-21", 19.8347, 75.8816, 710.0,
                "Ambad", "Badnapur", "Bhokardan", "Ghansawangi", "Jaffrabad", "Jalna", "Mantha", "Partur");
        add("Kolhapur", "Kolhapur", "MH-09", 16.7050, 74.2433, 1900.0,
                "Ajra", "Bavda", "Bhudargad", "Chandgad", "Gadhinglaj", "Hatkanangle", "Kagal",
                "Karvir", "Panhala", "Radhanagari", "Shahuwadi", "Shirol");
        add("Latur", "Latur", "MH-24", 18.4088, 76.5604, 780.0,
                "Ahmadpur", "Ausa", "Chakur", "Deoni", "Jalkot", "Latur", "Nilanga", "Renapur", "Shirur Anantpal", "Udgir");
        add("Mumbai City", "Mumbai City", "MH-01", 18.9388, 72.8354, 2200.0,
                "Mumbai City");
        add("Mumbai Suburban", "Mumbai Suburban", "MH-02", 19.1136, 72.8697, 2250.0,
                "Andheri", "Borivali", "Kurla");
        add("Nagpur", "Nagpur", "MH-31", 21.1458, 79.0882, 1100.0,
                "Bhiwapur", "Hingna", "Kalmeshwar", "Kamptee", "Katol", "Kuhi", "Mauda",
                "Nagpur Rural", "Nagpur Urban", "Narkhed", "Parseoni", "Ramtek", "Saoner", "Umred");
        add("Nanded", "Nanded", "MH-26", 19.1383, 77.3210, 910.0,
                "Ardhapur", "Bhokar", "Biloli", "Degloor", "Dharmabad", "Hadgaon", "Himayatnagar", "Kandhar",
                "Kinwat", "Loha", "Mahur", "Mudkhed", "Mukhed", "Naigaon", "Nanded", "Umri");
        add("Nandurbar", "Nandurbar", "MH-39", 21.3700, 74.2400, 840.0,
                "Akkalkuwa", "Akrani", "Nandurbar", "Navapur", "Shahada", "Taloda");
        add("Nashik", "Nashik", "MH-15", 19.9975, 73.7898, 700.0,
                "Baglan", "Chandwad", "Deola", "Dindori", "Igatpuri", "Kalwan", "Malegaon", "Nandgaon",
                "Nashik", "Niphad", "Peint", "Sinnar", "Surgana", "Trimbakeshwar", "Yeola");
        add("Osmanabad", "Osmanabad (Dharashiv)", "MH-25", 18.1861, 76.0419, 710.0,
                "Bhum", "Kalamb", "Lohara", "Omerga", "Osmanabad", "Paranda", "Tuljapur", "Washi");
        add("Palghar", "Palghar", "MH-48", 19.6967, 72.7699, 2350.0,
                "Dahanu", "Jawhar", "Mokhada", "Palghar", "Talasari", "Vasai", "Vikramgad", "Wada");
        add("Parbhani", "Parbhani", "MH-22", 19.2608, 76.7748, 860.0,
                "Gangakhed", "Jintur", "Manwath", "Palam", "Parbhani", "Pathri", "Purna", "Sailu", "Sonpeth");
        add("Pune", "Pune", "MH-12", 18.5204, 73.8567, 720.0,
                "Ambegaon", "Baramati", "Bhor", "Daund", "Haveli", "Indapur", "Junnar", "Khed",
                "Maval", "Mulshi", "Pune City", "Purandar", "Shirur", "Velhe");
        add("Raigad", "Raigad", "MH-46", 18.5158, 73.1822, 3100.0,
                "Alibag", "Karjat", "Khalapur", "Mahad", "Mangaon", "Mhasala", "Murud", "Panvel",
                "Pen", "Poladpur", "Roha", "Shrivardhan", "Sudhagad", "Tala", "Uran");
        add("Ratnagiri", "Ratnagiri", "MH-08", 16.9902, 73.3120, 3200.0,
                "Chiplun", "Dapoli", "Guhagar", "Khed", "Lanja", "Mandangad", "Rajapur", "Ratnagiri", "Sangameshwar");
        add("Sangli", "Sangli", "MH-10", 16.8524, 74.5815, 620.0,
                "Atpadi", "Jat", "Kadegaon", "Kavathe Mahankal", "Khanapur", "Miraj", "Palus", "Shirala", "Tasgaon", "Walwa");
        add("Satara", "Satara", "MH-11", 17.6805, 74.0183, 980.0,
                "Jaoli", "Karad", "Khandala", "Khatav", "Koregaon", "Mahabaleshwar", "Man", "Patan", "Phaltan", "Satara", "Wai");
        add("Sindhudurg", "Sindhudurg", "MH-07", 16.3492, 73.5594, 3250.0,
                "Devgad", "Dodamarg", "Kankavli", "Kudal", "Malvan", "Sawantwadi", "Vaibhavwadi", "Vengurla");
        add("Solapur", "Solapur", "MH-13", 17.6599, 75.9064, 540.0,
                "Akkalkot", "Barshi", "Karmala", "Madha", "Malshiras", "Mangalvedhe", "Mohol",
                "Pandharpur", "Sangole", "Solapur North", "Solapur South");
        add("Thane", "Thane", "MH-04", 19.2183, 72.9781, 2400.0,
                "Ambarnath", "Bhiwandi", "Kalyan", "Murbad", "Shahapur", "Thane", "Ulhasnagar");
        add("Wardha", "Wardha", "MH-32", 20.7453, 78.6022, 1060.0,
                "Arvi", "Ashti", "Deoli", "Hinganghat", "Karanja", "Samudrapur", "Seloo", "Wardha");
        add("Washim", "Washim", "MH-37", 20.1119, 77.1313, 850.0,
                "Karanja", "Malegaon", "Mangrulpir", "Manora", "Risod", "Washim");
        add("Yavatmal", "Yavatmal", "MH-29", 20.3899, 78.1307, 990.0,
                "Arni", "Babulgaon", "Darwha", "Digras", "Ghatanji", "Kalamb", "Kelapur", "Mahagaon",
                "Maregaon", "Ner", "Pusad", "Ralegaon", "Umarkhed", "Wani", "Yavatmal", "Zari Jamani");

        // Canonical spelling & official alias normalization
        ALIAS_MAP.put("ahilyanagar", "Ahmednagar");
        ALIAS_MAP.put("ahmadnagar", "Ahmednagar");
        ALIAS_MAP.put("ahmednagar (ahilyanagar)", "Ahmednagar");
        ALIAS_MAP.put("amarawati", "Amravati");
        ALIAS_MAP.put("chhatrapati sambhajinagar", "Aurangabad");
        ALIAS_MAP.put("chattrapati sambhajinagar", "Aurangabad");
        ALIAS_MAP.put("chatrapati sambhajinagar", "Aurangabad");
        ALIAS_MAP.put("sambhajinagar", "Aurangabad");
        ALIAS_MAP.put("aurangabad (chhatrapati sambhajinagar)", "Aurangabad");
        ALIAS_MAP.put("bid", "Beed");
        ALIAS_MAP.put("buldana", "Buldhana");
        ALIAS_MAP.put("gondiya", "Gondia");
        ALIAS_MAP.put("jalana", "Jalna");
        ALIAS_MAP.put("mumbai", "Mumbai City");
        ALIAS_MAP.put("mumbai city", "Mumbai City");
        ALIAS_MAP.put("greater mumbai", "Mumbai City");
        ALIAS_MAP.put("mumbai suburban", "Mumbai Suburban");
        ALIAS_MAP.put("dharashiv", "Osmanabad");
        ALIAS_MAP.put("dharashiv(usmanabad)", "Osmanabad");
        ALIAS_MAP.put("dharashiv (usmanabad)", "Osmanabad");
        ALIAS_MAP.put("osmanabad (dharashiv)", "Osmanabad");
        ALIAS_MAP.put("usmanabad", "Osmanabad");
        ALIAS_MAP.put("murum", "Osmanabad"); // Murum is an APMC town in Omerga taluka, Osmanabad
        ALIAS_MAP.put("raigarh", "Raigad");
        ALIAS_MAP.put("sholapur", "Solapur");
        ALIAS_MAP.put("vashim", "Washim");
        ALIAS_MAP.put("yeotmal", "Yavatmal");
    }

    private static void add(String canonical, String display, String code,
                            double lat, double lon, double rainfallMm, String... talukas) {
        List<String> tList = Collections.unmodifiableList(Arrays.asList(talukas));
        DistrictInfo info = new DistrictInfo(canonical, display, code, lat, lon, rainfallMm, tList);
        DISTRICTS.put(canonical.toLowerCase(Locale.ROOT), info);
        ALIAS_MAP.put(canonical.toLowerCase(Locale.ROOT), canonical);
    }

    public static List<DistrictInfo> getAllDistricts() {
        return new ArrayList<>(DISTRICTS.values());
    }

    public static int getDistrictCount() {
        return DISTRICTS.size();
    }

    public static DistrictInfo findDistrict(String raw) {
        String norm = normalizeDistrict(raw);
        if (norm.isEmpty()) return null;
        return DISTRICTS.get(norm.toLowerCase(Locale.ROOT));
    }

    public static String normalizeDistrict(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) return "";
        if ("ALL".equalsIgnoreCase(cleaned)) return "ALL";
        if (cleaned.contains(",")) {
            cleaned = cleaned.split(",")[0].trim();
        }
        String lower = cleaned.toLowerCase(Locale.ROOT);
        String mapped = ALIAS_MAP.get(lower);
        if (mapped != null) return mapped;

        // Fuzzy parenthetical match like "Dharashiv(Usmanabad)" or "Ahilyanagar"
        if (lower.contains("dharashiv") || lower.contains("usmanabad") || lower.contains("osmanabad")) {
            return "Osmanabad";
        }
        if (lower.contains("sambhajinagar")) {
            return "Aurangabad";
        }
        if (lower.contains("ahilyanagar") || lower.contains("ahmadnagar")) {
            return "Ahmednagar";
        }
        if (lower.contains("mumbai sub")) {
            return "Mumbai Suburban";
        }
        if (lower.equals("mumbai")) {
            return "Mumbai City";
        }
        return cleaned;
    }

    public static double[] getCoordinatesOrDefault(String district) {
        DistrictInfo info = findDistrict(district);
        if (info == null) {
            info = DISTRICTS.get("pune");
        }
        return new double[]{ info.lat, info.lon, info.annualRainfallMm };
    }
}
