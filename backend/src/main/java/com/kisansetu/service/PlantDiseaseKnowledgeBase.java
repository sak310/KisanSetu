package com.kisansetu.service;

import java.util.*;

/**
 * Verified crop disease knowledge base aligned with ICAR / MPKV / PlantVillage / PlantDoc classes.
 * Strictly separates ML image classification from verified preventive/cultural/biological management,
 * never prescribes unverified chemical dosages, and never recommends fertilizer as a cure for pathogen diseases.
 */
public final class PlantDiseaseKnowledgeBase {

    private PlantDiseaseKnowledgeBase() {}

    public static final class DiseaseInfo {
        public final String key;
        public final String crop;
        public final boolean healthy;
        public final String nameEn;
        public final String nameMr;
        public final String nameHi;
        public final String pathogenType; // FUNGAL | BACTERIAL | VIRAL | PEST | HEALTHY | UNKNOWN
        public final String symptomsEn;
        public final String symptomsMr;
        public final String symptomsHi;
        public final String contributingConditionsEn;
        public final String preventiveMeasuresEn;
        public final String preventiveMeasuresMr;
        public final String preventiveMeasuresHi;
        public final String treatmentGuidanceEn;
        public final String treatmentGuidanceMr;
        public final String treatmentGuidanceHi;
        public final String nutrientNoteEn;
        public final String consultExpertEn;
        public final String sourceCitation;

        public DiseaseInfo(
                String key, String crop, boolean healthy, String nameEn, String nameMr, String nameHi,
                String pathogenType, String symptomsEn, String symptomsMr, String symptomsHi,
                String contributingConditionsEn,
                String preventiveMeasuresEn, String preventiveMeasuresMr, String preventiveMeasuresHi,
                String treatmentGuidanceEn, String treatmentGuidanceMr, String treatmentGuidanceHi,
                String nutrientNoteEn, String consultExpertEn, String sourceCitation) {
            this.key = key;
            this.crop = crop;
            this.healthy = healthy;
            this.nameEn = nameEn;
            this.nameMr = nameMr;
            this.nameHi = nameHi;
            this.pathogenType = pathogenType;
            this.symptomsEn = symptomsEn;
            this.symptomsMr = symptomsMr;
            this.symptomsHi = symptomsHi;
            this.contributingConditionsEn = contributingConditionsEn;
            this.preventiveMeasuresEn = preventiveMeasuresEn;
            this.preventiveMeasuresMr = preventiveMeasuresMr;
            this.preventiveMeasuresHi = preventiveMeasuresHi;
            this.treatmentGuidanceEn = treatmentGuidanceEn;
            this.treatmentGuidanceMr = treatmentGuidanceMr;
            this.treatmentGuidanceHi = treatmentGuidanceHi;
            this.nutrientNoteEn = nutrientNoteEn;
            this.consultExpertEn = consultExpertEn;
            this.sourceCitation = sourceCitation;
        }
    }

    private static final Map<String, DiseaseInfo> KB = new LinkedHashMap<>();

    static {
        // TOMATO (10)
        put("Tomato___Bacterial_spot", "Tomato", false, "Bacterial Spot (Tomato)", "टोमॅटोवरील जिवाणूजन्य ठिपके (Bacterial Spot)", "टमाटर का जीवाणु धब्बा रोग", "BACTERIAL",
                "Small dark water-soaked circular spots on leaves and stems with yellow halos.",
                "पानांवर व देठावर पिवळसर कडा असलेले लहान काळे पाणचट ठिपके.",
                "पत्तियों और तने पर पीले घेरे वाले छोटे काले पानी जैसे धब्बे।",
                "Warm humid weather and overhead sprinkler/rain splash.",
                "Use certified disease-free seeds, avoid overhead watering, remove severely infected lower leaves, practice 2-3 year crop rotation.",
                "प्रमाणित बियाणे वापरा, तुषार/वरून पाणी देणे टाळा, रोगट पाने काढून नष्ट करा.",
                "प्रमाणित बीज उपयोग करें, ऊपर से सिंचाई से बचें, रोगग्रस्त पत्तियां हटाकर नष्ट करें।",
                "Apply copper-based bactericide only after verifying local KVK/CIBRC approved crop label; do NOT treat bacterial disease with chemical fertilizer.",
                "फक्त जवळच्या KVK/कृषी अधिकाऱ्याच्या मंजूर शिफारसीनुसार ताम्रयुक्त द्रावण वापरा; खताने हा रोग बरा होत नाही.",
                "केवल नजदीकी KVK/कृषि अधिकारी की अनुशंसा पर स्वीकृत उपचार अपनाएं; खाद से जीवाणु रोग ठीक नहीं होता।",
                "Avoid excess nitrogen fertilization during active infection as succulent growth worsens bacterial spread.",
                "Consult KVK / Taluka Agriculture Officer immediately if spots spread rapidly to fruit.",
                "ICAR-IIHR / MPKV Tomato Crop Protection Guide");

        put("Tomato___Early_blight", "Tomato", false, "Early Blight (Tomato)", "टोमॅटोवरील लवकर येणारा करपा (Early Blight)", "टमाटर का अगेती झुलसा", "FUNGAL",
                "Dark brown concentric target-ring spots starting on older lower leaves, causing yellowing and defoliation.",
                "खालच्या जुन्या पानांवर गोल चक्राकार तपकिरी ठिपके पडून पाने पिवळी पडतात.",
                "निचली पुरानी पत्तियों पर छल्लेदार भूरे धब्बे और पत्तियों का पीला पड़कर झड़ना।",
                "Alternating warm dry spells and morning dew / high humidity.",
                "Mulch soil to prevent soil splash, remove infected basal foliage, space plants for airflow, rotate non-solanaceous crops.",
                "जमिनीवर मल्चिंग करा, खालची रोगट पाने काढून टाका, हवा खेळती ठेवा.",
                "मिट्टी पर मल्चिंग करें, निचली रोगग्रस्त पत्तियां हटाएं, पौधों में उचित दूरी रखें।",
                "Adopt biological Trichoderma soil enrichment beforehand; for approved CIBRC fungicide selection consult your local Krishi Vigyan Kendra.",
                "प्रतिबंधात्मक जैविक ट्रायकोडर्मा वापरा; बुरशीनाशक निवड व प्रमाणासाठी KVK सल्ला घ्या.",
                "जैविक ट्राइकोडर्मा का उपयोग करें; स्वीकृत फफूंदनाशी के लिए स्थानीय KVK से सलाह लें।",
                "Ensure balanced Potassium (K) as K-deficient plants show higher Alternaria susceptibility; do not treat fungal spots with urea.",
                "Consult agronomist if more than 15-20% canopy shows lesions.",
                "ICAR-IIHR Tomato Disease Advisory");

        put("Tomato___Late_blight", "Tomato", false, "Late Blight (Tomato)", "टोमॅटोवरील उशिरा येणारा करपा (Late Blight)", "टमाटर का पछेती झुलसा", "FUNGAL",
                "Large pale-green to dark water-soaked blotches on leaves/stems with whitish fungal growth under humid conditions.",
                "पानांवर मोठे पाणचट काळपट डाग व दमट हवेत पानांखाली पांढरट बुरशी.",
                "पत्तियों व तनों पर बड़े पानी जैसे काले धब्बे और नमी में नीचे सफेद फफूंद।",
                "Cool misty weather, prolonged leaf wetness, cloudy rain.",
                "Strictly avoid night irrigation/sprinklers, ensure field drainage, immediately destroy badly blighted plants outside field.",
                "संध्याकाळी/रात्री पाणी देणे टाळा, निचरा चांगला ठेवा, रोगट झाडे शेताबाहेर नष्ट करा.",
                "शाम/रात में सिंचाई से बचें, जल निकासी सुधारें और गंभीर संक्रमित पौधे खेत से हटाएं।",
                "Seek urgent KVK/DSAO guidance for approved oomycete fungicide spray schedule; never guess dosages.",
                "तातडीने तालुका कृषी अधिकारी किंवा KVK कडून अधिकृत फवारणी सल्ला घ्या.",
                "तत्काल KVK/कृषि अधिकारी से स्वीकृत फफूंदनाशी मार्गदर्शन लें; अनुमान से दवा न डालें।",
                "Fertilizers cannot stop Late Blight; pause foliar Urea immediately.",
                "Contact Agricultural Officer immediately — Late Blight spreads rapidly across cool wet fields.",
                "ICAR-IIHR / CPRI Blight Warning System");

        put("Tomato___Leaf_Mold", "Tomato", false, "Leaf Mold (Tomato)", "टोमॅटोवरील लीफ मोल्ड (बुरशी)", "टमाटर पर्ण मोल्ड रोग", "FUNGAL",
                "Yellow patches on upper leaf surface with olive-green velvety mold underneath.",
                "पानांच्या वरच्या भागावर पिवळे डाग व खालच्या बाजूला मखमली हिरवट-तपकिरी बुरशी.",
                "ऊपरी सतह पर पीले धब्बे और निचली सतह पर जैतून-हरी मखमली फफूंद।",
                "High humidity (>85%) especially in polyhouses/shade-nets or dense foliage.",
                "Improve ventilation in polyhouse/field, prune lower leaves, drip irrigate at morning only.",
                "पॉलीहाऊसमध्ये हवा खेळती ठेवा, खालची पाने छाटा, सकाळीच ठिबक सिंचन करा.",
                "पॉलीहाउस/खेत में हवा का प्रवाह बढ़ाएं, निचली पत्तियां छांटें।",
                "Consult horticulture/KVK specialist if persistent in protected cultivation; avoid fertilizer sprays.",
                "प्रकोप कायम राहिल्यास KVK तज्ञांकडून अधिकृत सल्ला घ्या.",
                "नियंत्रण न होने पर कृषि विशेषज्ञ से स्वीकृत उपचार पूछें।",
                "Avoid excess nitrogen foliage crowding.",
                "Consult KVK if underside velvet mold spreads across upper canopy.",
                "MPKV Protected Cultivation Advisory");

        put("Tomato___Septoria_leaf_spot", "Tomato", false, "Septoria Leaf Spot", "टोमॅटोवरील सेप्टोरिया पान ठिपके", "टमाटर सेप्टोरिया पत्ती धब्बा", "FUNGAL",
                "Numerous tiny circular spots with dark brown margins and light-gray centers on lower leaves.",
                "खालच्या पानांवर मध्यभागी राखाडी व कडेला गडद तपकिरी असंख्य लहान ठिपके.",
                "निचली पत्तियों पर गहरे भूरे किनारे व हल्के स्लेटी केंद्र वाले छोटे गोल धब्बे।",
                "Wet foliage and warm temperatures (20-25 C).",
                "Stake/trellis tomato vines off soil, mulch base, remove lower spotted leaves cleanly.",
                "झाडांना आधार द्या (ताटी/सुतळी), मल्चिंग करा, रोगट खालची पाने काढा.",
                "पौधों को सहारा दें ताकि पत्तियां मिट्टी से न छूएं; संक्रमित निचली पत्तियां हटाएं।",
                "Maintain field sanitation; verify approved copper/fungicide option with KVK if spreading rapidly.",
                "शेतातील स्वच्छता ठेवा; जास्त प्रादुर्भाव असल्यास KVK कडून मंजूर फवारणी विचारा.",
                "खेत साफ रखें; अधिक प्रकोप पर KVK से अनुशंसित उपचार की सलाह लें।",
                "Fertilizer will not cure fungal spots; avoid wet-canopy nitrogen sprays.",
                "Consult agricultural expert if lower defoliation moves above mid-canopy.",
                "ICAR Tomato Pathology Reference");

        put("Tomato___Spider_mites", "Tomato", false, "Two-Spotted Spider Mites", "टोमॅटोवरील लाल कोळी (Spider Mites)", "टमाटर का माइट (मकड़ी कीट)", "PEST",
                "Yellowish stippling/speckling on leaves with fine silken webbing underneath.",
                "पानांवर बारीक पिवळसर ठिपके व पानांखाली सूक्ष्म कोळीचे जाळे.",
                "पत्तियों पर बारीक पीले धब्बे और नीचे हल्का मकड़ी जैसा जाला।",
                "Hot dry dusty field conditions.",
                "Reduce field dust, conserve predatory mites, wash foliage gently with clean water jet or neem-oil formulation.",
                "धूळ कमी करा, मित्रकीटकांचे संरक्षण करा, निंबोळी अर्काची किंवा स्वच्छ पाण्याची फवारणी करा.",
                "धूल से बचाव करें, लाभदायक कीट बचाएं और नीम तेल/स्वच्छ पानी का उपयोग करें।",
                "Use approved miticide/neem formulation only under local KVK/label guidance (insecticides/fertilizers do not kill mites reliably).",
                "मंजूर कोळीनाशक किंवा निंबोळी अर्कासाठी कृषी कार्यालयाची शिफारस घ्या.",
                "केवल KVK द्वारा अनुशंसित माइटनाशी या नीम आधारित घोल की सलाह लें।",
                "Ensure plants are not moisture-stressed; dry stressed plants attract heavy mite flare-ups.",
                "Consult KVK entomologist if webbing covers growing tips.",
                "ICAR-NCIPM Integrated Pest Management");

        put("Tomato___Target_Spot", "Tomato", false, "Target Spot (Tomato)", "टोमॅटोवरील टार्गेट स्पॉट", "टमाटर टारगेट स्पॉट रोग", "FUNGAL",
                "Small necrotic lesions expanding into concentric rings with yellow halos on leaves and fruit.",
                "पानांवर व फळांवर गोल वलयांकित काळे ठिपके व पिवळे कडे.",
                "पत्तियों और फलों पर छल्लेदार काले धब्बे।",
                "Warm temperatures with high leaf wetness.",
                "Improve air circulation, prune old leaves, sanitize stakes/tools between seasons.",
                "वायूवीजन वाढवा, जुनी पाने छाटा, पिकांचा फेरपालट करा.",
                "हवा का आवागमन बढ़ाएं, पुरानी पत्तियां हटाएं, फसल चक्र अपनाएं।",
                "Remove infected debris and verify approved spray with local KVK/CIBRC list.",
                "रोगट अवशेष नष्ट करा व मंजूर बुरशीनाशकासाठी KVK सल्ला घ्या.",
                "संक्रमित अवशेष हटाएं और KVK से प्रमाणित उपचार की सलाह लें।",
                "Fertilizers alone cannot cure fungal Target Spot.",
                "Consult agricultural officer before fruit lesions escalate.",
                "ICAR Horticultural Crop Disease Guide");

        put("Tomato___Yellow_Leaf_Curl_Virus", "Tomato", false, "Tomato Yellow Leaf Curl Virus (TYLCV)", "टोमॅटोवरील पर्णगुच्छ / यलो लीफ कर्ल विषाणू", "टमाटर पीत पर्ण कुंचन वायरस (TYLCV)", "VIRAL",
                "Upward cupping and curling of leaves with yellow margins, severe plant stunting and flower drop.",
                "पाने वरच्या बाजूला दुमडणे, कडा पिवळ्या पडणे, झाडाची वाढ खुंटणे.",
                "पत्तियों का ऊपर की ओर मुड़ना, किनारे पीले पड़ना और पौधे का बौना रहना।",
                "Spread by whitefly insect vectors.",
                "Install yellow sticky traps, erect nylon insect-proof net nurseries, rogue out severely infected young plants immediately, control weeds.",
                "पिवळे चिकट सापळे लावा, रोपवाटिकेत किडीविरोधी जाळी वापरा, विषाणूग्रस्त झाडे उपटून नष्ट करा.",
                "पीले चिपचिपे ट्रैप लगाएं, नर्सरी में कीट-रोधी जाली उपयोग करें और संक्रमित पौधे उखाड़कर नष्ट करें।",
                "Viral infection has NO direct chemical cure; manage whitefly vector via neem/KVK-approved IPM. Never apply chemical fertilizer to 'recover' viral plants.",
                "विषाणू रोगावर थेट औषध नाही; पांढऱ्या माशीच्या नियंत्रणासाठी एकात्मिक कीड व्यवस्थापन करा. खत देऊन रोग बरा होत नाही.",
                "वायरस का सीधा रासायनिक इलाज नहीं है; सफेद मक्खी (वेक्टर) को नियंत्रित करें। खाद से वायरस ठीक नहीं होता।",
                "Balanced nutrients help healthy remaining plants; uprooted viral plants should not be composted on field bunds.",
                "Contact KVK immediately if >5% plants show curling in vegetative stage.",
                "ICAR-IIHR Viral Disease IPM");

        put("Tomato___Mosaic_virus", "Tomato", false, "Tomato Mosaic Virus (ToMV)", "टोमॅटो मोझॅक विषाणू", "टमाटर मोज़ेक वायरस", "VIRAL",
                "Mottled light and dark green mosaic patterns on leaves with leaf distortion.",
                "पानांवर फिकट आणि गडद हिरवे चट्टे व पानांचा आकार वेडावाकडा होणे.",
                "पत्तियों पर हल्के व गहरे हरे धब्बे (मोज़ेक) और पत्तियों का सिकुड़ना।",
                "Mechanical transmission via contaminated hands, pruning tools, or seed.",
                "Wash hands with soap/milk before handling plants, disinfect tools, remove affected plants safely, avoid tobacco use near tomato.",
                "काम करण्यापूर्वी हात स्वच्छ धुवा, कात्री/साधने निर्जंतुक करा, रोगट झाडे काढून टाका.",
                "छंटाई के औजार साफ रखें, हाथ साबुन से धोकर पौधे छुएं और संक्रमित पौधे अलग करें।",
                "No curative spray exists for viral disease; strictly practice field hygiene & resistant varieties in next planting.",
                "विषाणू रोगावर थेट औषध उपलब्ध नाही; पुढच्या हंगामात रोगप्रतिकारक वाण निवडा.",
                "वायरस पर कोई सीधा छिड़काव असर नहीं करता; स्वच्छता व प्रतिरोधी किस्म अपनाएं।",
                "Do NOT apply extra nitrogen or foliar sprays thinking mosaic is nutrient deficiency.",
                "Consult KVK horticulture specialist for confirmation against nutrient deficiency.",
                "ICAR-IIHR Tomato Virology Bulletin");

        put("Tomato___Healthy", "Tomato", true, "Healthy Tomato Leaf", "निरोगी टोमॅटो पीक", "स्वस्थ टमाटर फसल", "HEALTHY",
                "Uniform vibrant green foliage without spots, curling, mold, or insect damage.",
                "पाने हिरवीगार असून डाग, करपा किंवा किडींची लक्षणे नाहीत.",
                "पत्ती पूरी तरह स्वस्थ व हरी-भरी है; कोई रोग या कीट लक्षण नहीं।",
                "Good irrigation and field hygiene.",
                "Continue routine weekly scouting, yellow sticky traps, and drip irrigation checks.",
                "आठवड्याचे निरीक्षण व वेळेवर ठिबक सिंचन सुरू ठेवा.",
                "साप्ताहिक निगरानी, साफ-सफाई और संतुलित सिंचाई जारी रखें।",
                "No disease treatment needed.", "कोणत्याही रोग उपचाराची गरज नाही.", "किसी रोग उपचार की आवश्यकता नहीं।",
                "Follow standard growth-stage balanced nutrition schedule.",
                "Consult agricultural expert only if new symptoms emerge later.",
                "PlantVillage & PlantDoc Reference Class");

        // POTATO (3)
        put("Potato___Early_blight", "Potato", false, "Early Blight (Potato)", "बटाट्यावरील लवकर येणारा करपा", "आलू का अगेती झुलसा", "FUNGAL",
                "Small dark-brown spots with concentric bullseye rings on older potato foliage.",
                "बटाट्याच्या खालच्या पानांवर गोल चक्राकार तपकिरी डाग.",
                "आलू की पुरानी पत्तियों पर छल्लेदार भूरे धब्बे।",
                "Warm days followed by humid nights.",
                "Use certified disease-free seed tubers, maintain adequate earthing up, avoid water stress.",
                "प्रमाणित बियाणे वापरा, योग्य भर (माती लावणे) द्या, पाण्याचा ताण टाळा.",
                "रोग-मुक्त प्रमाणित बीज आलू उपयोग करें और समय पर मिट्टी चढ़ाएं।",
                "Consult KVK / CPRI Potato Blight guideline for approved preventive bio/fungicide options.",
                "अधिकृत फवारणी व प्रमाणासाठी KVK किंवा कृषी अधिकाऱ्याचा सल्ला घ्या.",
                "स्वीकृत फफूंदनाशी मार्गदर्शन हेतु KVK से संपर्क करें।",
                "Ensure balanced Potassium nutrition; avoid over-irrigation and urea excess.",
                "Consult KVK immediately if spots expand to upper stems.",
                "ICAR-CPRI Potato Protection Manual");

        put("Potato___Late_blight", "Potato", false, "Late Blight (Potato)", "बटाट्यावरील उशिरा येणारा करपा", "आलू का पछेती झुलसा", "FUNGAL",
                "Irregular water-soaked black lesions on leaf margins and stems turning brown/rotted quickly.",
                "पानांच्या कडा व खोडावर काळपट पाणचट डाग पडून पाने झपाट्याने सडतात.",
                "पत्तियों के किनारों व तने पर पानी जैसे काले धब्बे और तेजी से सड़न।",
                "Cool cloudy humid weather or unseasonal rain.",
                "Earth up tubers well to block spore wash into tubers, eliminate cull piles, stop overhead water.",
                "बटाट्याला योग्य मातीची भर द्या, वरून पाणी बंद करा, सडलेले अवशेष नष्ट करा.",
                "कंद ढकने हेतु मिट्टी अच्छे से चढ़ाएं, खराब ढेर हटाएं व बारिश में जल निकासी रखें।",
                "Urgent disease: contact KVK/Agriculture Officer immediately for verified Late Blight schedule; never apply arbitrary pesticides.",
                "तात्काळ कृषी अधिकारी किंवा KVK कडून प्रमाणित करपा नियंत्रण सल्ला घ्या.",
                "तत्काल KVK/कृषि अधिकारी से पछेती झुलसा नियंत्रण सलाह लें।",
                "Do NOT apply foliar nitrogen fertilizers during active Late Blight.",
                "Immediate expert consultation recommended — severe crop loss risk within days.",
                "ICAR-CPRI Late Blight Management");

        put("Potato___Healthy", "Potato", true, "Healthy Potato Leaf", "निरोगी बटाटा पीक", "स्वस्थ आलू फसल", "HEALTHY",
                "Deep green healthy leaves free from blight blotches or viral mottling.",
                "पाने निरोगी व हिरवीगार आहेत.", "पत्तियां स्वस्थ एवं रोग-मुक्त हैं।",
                "Healthy cultivation.", "Continue weekly blight scouting especially during cloudy weather.",
                "ढगाळ हवामानात आठवड्यातून एकदा करपा तपासणी सुरू ठेवा.",
                "बादल वाले मौसम में नियमित निगरानी जारी रखें।",
                "No treatment needed.", "उपचाराची आवश्यकता नाही.", "कोई उपचार आवश्यक नहीं।",
                "Follow stage-appropriate NPK & earthing schedule.", "Consult expert if foliage spots appear.",
                "PlantVillage & CPRI Baseline");

        // MAIZE (4)
        put("Maize___Gray_leaf_spot", "Maize", false, "Gray Leaf Spot (Maize)", "मक्यावरील ग्रे लीफ स्पॉट", "मक्का का ग्रे लीफ स्पॉट", "FUNGAL",
                "Rectangular tan-to-gray lesions bounded by parallel leaf veins.",
                "पानांच्या शिरांच्या समांतर आयताकृती राखाडी-तपकिरी डाग.",
                "पत्तियों की नसों के बीच आयताकार भूरे-स्लेटी धब्बे।",
                "Warm humid weather and continuous maize monocropping.",
                "Rotate maize with legumes (Soybean/Gram), incorporate/remove infected stover after harvest, choose resistant hybrids.",
                "मक्याचा कडधान्यांसोबत फेरपालट करा, काढणीनंतर रोगट अवशेष नष्ट करा.",
                "मक्का के बाद दलहनी फसल चक्र अपनाएं और फसल अवशेष साफ करें।",
                "Consult KVK / ICAR-IIMR for approved management if upper cob-leaf is threatened.",
                "कणसाच्या वरच्या पानांवर प्रादुर्भाव असल्यास KVK कडून मंजूर फवारणी विचारा.",
                "भुट्टे के पास की पत्तियों तक फैलने पर KVK से सलाह लें।",
                "Balanced nutrition maintains stalk health; fertilizers do not cure lesions directly.",
                "Consult agricultural expert if lesions coalesce before silking.",
                "ICAR-IIMR Maize Pathology Guide");

        put("Maize___Common_rust", "Maize", false, "Common Rust (Maize)", "मक्यावरील तांबेरा (Common Rust)", "मक्का का सामान्य रतुआ (Rust)", "FUNGAL",
                "Small cinnamon-brown powdery pustules scattered on both upper and lower leaf surfaces.",
                "पानांच्या दोन्ही बाजूला तपकिरी-तांबूस पावडरसारखे फोड.",
                "पत्तियों की दोनों सतहों पर दालचीनी जैसे भूरे उभरे दाने।",
                "Cool moist mornings and wind-borne spores.",
                "Select rust-tolerant maize hybrids and avoid late out-of-season overlapping sowings.",
                "तांबेरा प्रतिबंधक वाण निवडा व वेळेवर पेरणी करा.",
                "रतुआ प्रतिरोधी संकर किस्म चुनें और समय पर बुवाई करें।",
                "Mild lower-leaf rust rarely harms grain yield; verify with KVK before any chemical intervention.",
                "सौम्य तांबेरा असल्यास फवारणीची गरज नसते; जास्त असल्यास KVK सल्ला घ्या.",
                "हल्के प्रकोप में उपचार आवश्यक नहीं; अधिक फैलाव पर KVK से सलाह लें।",
                "Fertilizers will not remove fungal rust pustules.",
                "Consult agronomist if severe rust appears before tasseling.",
                "ICAR-IIMR Maize Rust Advisory");

        put("Maize___Northern_Leaf_Blight", "Maize", false, "Northern Corn Leaf Blight", "मक्यावरील नॉर्दर्न लीफ ब्लाईट (करपा)", "मक्का का उत्तरी पर्ण झुलसा", "FUNGAL",
                "Long elliptical cigar-shaped grayish-green to tan necrotic lesions along leaves.",
                "पानांवर सिगारच्या आकाराचे लांबट तपकिरी-राखाडी करप्याचे डाग.",
                "पत्तियों पर लंबे सिगार के आकार के भूरे-स्लेटी धब्बे।",
                "Frequent rain/dew and moderate temperatures.",
                "Deep plow infected crop residue after harvest, rotate with non-cereal crops, grow resistant hybrids.",
                "काढणीनंतर खोल नांगरट करा, पिकांचा फेरपालट करा, रोगप्रतिकारक वाण वापरा.",
                "कटाई के बाद अवशेष नष्ट करें, दलहन से फसल चक्र रखें।",
                "Verify approved crop-protection measures with local KVK if lesions spread onto ear leaves early.",
                "कणसाजवळ प्रादुर्भाव वाढत असल्यास KVK चे मार्गदर्शन घ्या.",
                "प्रारंभिक फैलाव में KVK विशेषज्ञ से अनुशंसित प्रबंधन पूछें।",
                "Maintain balanced Potassium; avoid excessive late urea.",
                "Consult expert if upper leaves dry out before grain filling.",
                "ICAR-IIMR / PlantDoc Maize Field Guide");

        put("Maize___Healthy", "Maize", true, "Healthy Maize Leaf", "निरोगी मका पीक", "स्वस्थ मक्का फसल", "HEALTHY",
                "Clean green maize blades without rust pustules or blight stripes.",
                "मक्याची पाने निरोगी व हिरवीगार आहेत.", "मक्का की पत्तियां स्वस्थ एवं रोग-मुक्त हैं।",
                "Healthy crop stand.", "Continue monitoring for Fall Armyworm in whorl and seasonal moisture.",
                "पोंग्यात लष्करी अळी (FAW) साठी नियमित पाहणी सुरू ठेवा.",
                "फॉल आर्मीवर्म कीट और नमी की नियमित निगरानी रखें।",
                "No disease treatment needed.", "उपचाराची आवश्यकता नाही.", "कोई उपचार आवश्यक नहीं।",
                "Follow standard growth-stage nutrient schedule.", "Consult expert if leaf spots appear.",
                "PlantVillage & IIMR Reference");

        // GRAPES (4)
        put("Grapes___Black_rot", "Grapes", false, "Black Rot (Grapes)", "द्राक्षावरील ब्लॅक रॉट (काळा कुजवा)", "अंगूर का ब्लैक रॉट रोग", "FUNGAL",
                "Reddish-brown circular leaf spots containing tiny black fungal fruiting dots; berries turn black & shrivel.",
                "पानांवर लालसर-तपकिरी गोल डाग व त्यावर काळे बारीक ठिपके; मणी काळे पडून आकसतात.",
                "पत्तियों पर लाल-भूरे धब्बे व काले बिंदू; अंगूर के दाने काले पड़कर सिकुड़ते हैं।",
                "Warm wet weather during spring/early monsoon flush.",
                "Prune and destroy mummified berries and infected tendrils, maintain open canopy airflow, clear vineyard floor.",
                "वाळलेले मणी व रोगट काड्या छाटून नष्ट करा, वेलींवर हवा खेळती ठेवा.",
                "सूखे संक्रमित दाने व टहनियां काटकर नष्ट करें और हवा का प्रवाह बढ़ाएं।",
                "Follow ICAR-NRCG (National Research Centre for Grapes, Pune) approved spray schedule via local vineyard adviser.",
                "पुणे स्थित राष्ट्रीय द्राक्ष संशोधन केंद्र (ICAR-NRCG) च्या अधिकृत वेळापत्रकाप्रमाणे मार्गदर्शन घ्या.",
                "ICAR-NRCG पुणे के स्वीकृत अंगूर रोग प्रबंधन कार्यक्रम का पालन करें।",
                "Avoid excessive canopy nitrogen which slows drying inside bunch zone.",
                "Consult ICAR-NRCG / KVK Grape specialist immediately before flowering/berry set.",
                "ICAR-NRCG Pune Vineyard Health Guide");

        put("Grapes___Esca_Black_Measles", "Grapes", false, "Esca / Black Measles (Grapes)", "द्राक्षावरील एस्का / ब्लॅक मीझल्स", "अंगूर का एस्का (ब्लैक मीज़ल्स)", "FUNGAL",
                "Tiger-stripe interveinal yellowing/reddening/necrosis on leaves with dark speckles on berries.",
                "पानांच्या शिरांच्या मध्ये वाघाच्या पट्ट्यांसारखे पिवळे-लालसर वाळलेले पट्टे.",
                "पत्तियों की नसों के बीच बाघ की धारियों जैसा पीला-लाल सूखना।",
                "Wood-colonizing fungal pathogens entering pruning wounds.",
                "Avoid large pruning wounds in wet weather, sanitize pruning secateurs with disinfectant between vines, protect cuts.",
                "पावसात मोठी छाटणी टाळा, कात्री प्रत्येक वेलीनंतर निर्जंतुक करा, कापलेल्या भागावर पेस्ट लावा.",
                "बारिश में भारी छंटाई न करें, औजार कीटाणुरहित रखें और कटे सिरों पर सुरक्षित पेस्ट लगाएं।",
                "Wood-trunk infection requires ICAR-NRCG viticulture pruning/wound care guidance; chemical fertilizer does not cure Esca.",
                "खोड रोगासाठी ICAR-NRCG तज्ञांचा सल्ला घ्या; खताने हा रोग बरा होत नाही.",
                "तने के रोग हेतु ICAR-NRCG अंगूर विशेषज्ञ से परामर्श लें।",
                "Avoid drought stress and extreme nitrogen imbalance.",
                "Consult ICAR-NRCG Pune / DSAO Horticulture Officer for vine rehabilitation.",
                "ICAR-NRCG Vineyard Trunk Pathology");

        put("Grapes___Leaf_blight", "Grapes", false, "Isariopsis Leaf Blight (Grapes)", "द्राक्षावरील पान करपा (Leaf Blight)", "अंगूर का पर्ण झुलसा (Leaf Blight)", "FUNGAL",
                "Dark brown irregular necrotic patches coalescing along grape leaf margins causing premature leaf drop.",
                "पानांवर गडद तपकिरी अनियमित डाग एकमेकांत मिसळून पाने गळून पडतात.",
                "पत्तियों पर गहरे भूरे अनियमित धब्बे मिलकर पत्तियों का समय से पहले झड़ना।",
                "Late-season humidity, heavy dew, or unseasonal rain.",
                "Improve trellis airflow, gather and destroy fallen diseased leaves away from vineyard.",
                "पडलेली रोगट पाने गोळा करून नष्ट करा आणि वेलींमधील हवा खेळती ठेवा.",
                "गिरी हुई संक्रमित पत्तियां हटाएं और बेलों में हवा संचार बढ़ाएं।",
                "Verify ICAR-NRCG / CIBRC approved vineyard fungicide options with Horticulture Officer.",
                "फलोत्पादन अधिकारी किंवा ICAR-NRCG च्या अधिकृत मार्गदर्शनानुसार उपचार करा.",
                "उद्यान अधिकारी या ICAR-NRCG की अनुशंसित सलाह अनुसार प्रबंधन करें।",
                "Do not apply foliar fertilizers over blighted tissue.",
                "Consult grape expert if >20% foliage blights prior to harvest.",
                "ICAR-NRCG Pune Advisory");

        put("Grapes___Healthy", "Grapes", true, "Healthy Grapevine Leaf", "निरोगी द्राक्ष पान", "स्वस्थ अंगूर की पत्ती", "HEALTHY",
                "Deep green lobed grape leaf without black rot, mildew, or tiger-stripe necrosis.",
                "द्राक्षाचे पान हिरवेगार व निरोगी आहे.", "अंगूर की पत्ती पूर्णतः स्वस्थ और हरी है।",
                "Healthy vineyard canopy.", "Maintain regular downy/powdery mildew preventive monitoring per ICAR-NRCG.",
                "हवामानानुसार डाऊनी व भुरी रोगाची नियमित तपासणी सुरू ठेवा.",
                "मौसम के अनुसार नियमित फफूंद निगरानी जारी रखें।",
                "No disease treatment needed.", "उपचाराची आवश्यकता नाही.", "कोई उपचार आवश्यक नहीं।",
                "Follow viticulture stage fertigation schedule.", "Consult NRCG if spots appear after rain.",
                "PlantVillage & PlantDoc Reference");

        // SOYBEAN (1)
        put("Soybean___Healthy", "Soybean", true, "Healthy Soybean Leaf", "निरोगी सोयाबीन पान", "स्वस्थ सोयाबीन की पत्ती", "HEALTHY",
                "Clean green trifoliate soybean leaf free of rust, mosaic, or defoliator damage.",
                "सोयाबीनचे पान हिरवेगार व निरोगी आहे.", "सोयाबीन की पत्ती स्वस्थ एवं रोग-मुक्त है।",
                "Healthy legume canopy.", "Continue weekly yellow sticky trap & pod-borer scouting; note that training dataset only covers healthy Soybean class.",
                "पिवळे सापळे व शेंगा पोखरणारी अळी यांसाठी नियमित पाहणी ठेवा (प्रशिक्षण डेटासेटमध्ये फक्त निरोगी सोयाबीन वर्ग उपलब्ध आहे).",
                "नियमित कीट व फली छेदक निगरानी रखें (प्रशिक्षण डेटासेट में केवल स्वस्थ सोयाबीन वर्ग शामिल है)।",
                "No disease treatment needed; if yellow mosaic or rust symptoms are observed visually, consult KVK directly (model not trained on Soybean diseases).",
                "पाने पिवळी किंवा तांबेरा दिसल्यास थेट KVK सल्ला घ्या (सोयाबीन रोगांचे वर्ग डेटासेटमध्ये नाहीत).",
                "यदि पीलापन या रतुआ लक्षण दिखें तो सीधे KVK से सलाह लें।",
                "Legumes fix N biologically; focus on P, K, Sulphur at sowing.",
                "Consult KVK immediately if abnormal mottling or rust appears on field leaves.",
                "PlantVillage & PlantDoc Soybean Baseline");
    }

    private static void put(String key, String crop, boolean healthy, String nameEn, String nameMr, String nameHi,
                            String type, String symEn, String symMr, String symHi, String condEn,
                            String prevEn, String prevMr, String prevHi, String trEn, String trMr, String trHi,
                            String nutEn, String expEn, String src) {
        KB.put(key, new DiseaseInfo(key, crop, healthy, nameEn, nameMr, nameHi, type,
                symEn, symMr, symHi, condEn, prevEn, prevMr, prevHi, trEn, trMr, trHi, nutEn, expEn, src));
    }

    public static DiseaseInfo lookup(String canonicalClassKey) {
        if (canonicalClassKey == null) return null;
        return KB.get(canonicalClassKey.trim());
    }

    public static List<String> getSupportedCrops() {
        return Arrays.asList("Tomato", "Potato", "Maize", "Grapes", "Soybean");
    }

    public static int size() {
        return KB.size();
    }
}
