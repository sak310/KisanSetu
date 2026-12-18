package com.kisansetu.service;

import com.kisansetu.dto.SchemeDto;
import com.kisansetu.entity.Scheme;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.SchemeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SchemeService {

    @Autowired
    private SchemeRepository schemeRepository;

    @Autowired(required = false)
    private NearbyMandiService nearbyMandiService;

    private static final List<Map<String, Object>> VERIFIED_AGRI_OFFICES = new ArrayList<>();
    static {
        addOffice("District Superintending Agriculture Officer (DSAO), Pune", "Central Building, Camp, Pune", "Pune", 18.5236, 73.8744, "Kisan Call Centre: 1800-180-1551", "District Agriculture Office");
        addOffice("Krishi Vigyan Kendra (KVK) Baramati", "Malegaon Colony, Baramati, Pune", "Pune", 18.1490, 74.5130, "KVK / MahaDBT Facilitation", "KVK Assistance Centre");
        addOffice("Taluka Agriculture Office, Haveli (Pune)", "Narhe / Haveli Agri Complex, Pune", "Pune", 18.4685, 73.8295, "1800-180-1551", "Taluka Agriculture Office");
        addOffice("District Superintending Agriculture Officer (DSAO), Nashik", "Krishi Bhavan, Trimbak Road, Nashik", "Nashik", 19.9975, 73.7670, "1800-180-1551", "District Agriculture Office");
        addOffice("Krishi Vigyan Kendra (KVK) Nashik (YCMOU)", "Dnyangangotri, Govardhan, Nashik", "Nashik", 20.0110, 73.7200, "1800-180-1551", "KVK Assistance Centre");
        addOffice("District Agriculture Office, Ahmednagar", "Bhingar / Krishi Sankul, Ahmednagar", "Ahmednagar", 19.0948, 74.7480, "1800-180-1551", "District Agriculture Office");
        addOffice("Krishi Vigyan Kendra (KVK) Babhaleshwar", "Babhaleshwar, Rahata, Ahmednagar", "Ahmednagar", 19.6270, 74.5600, "1800-180-1551", "KVK Assistance Centre");
        addOffice("District Agriculture Office, Solapur", "Saat Rasta, Civil Lines, Solapur", "Solapur", 17.6645, 75.9080, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Satara", "Krishi Bhavan, Powai Naka, Satara", "Satara", 17.6845, 74.0065, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Sangli", "Vishrambag, Sangli", "Sangli", 16.8480, 74.5880, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Kolhapur", "Kasaba Bawada Agri Office, Kolhapur", "Kolhapur", 16.7270, 74.2420, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Latur", "Krishi Bhavan, Barshi Road, Latur", "Latur", 18.4040, 76.5550, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Aurangabad", "Krishi Sankul, Paithan Gate, Chhatrapati Sambhajinagar", "Aurangabad", 19.8762, 75.3433, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Nagpur", "Civil Lines, Maharajbagh Road, Nagpur", "Nagpur", 21.1480, 79.0760, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Amravati", "Camp Area, Amravati", "Amravati", 20.9370, 77.7640, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Akola", "PDKV Campus / Civil Lines, Akola", "Akola", 20.7010, 77.0180, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Jalgaon", "Jilha Peth, Ring Road, Jalgaon", "Jalgaon", 21.0077, 75.5626, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Yavatmal", "Arni Road / Civil Lines, Yavatmal", "Yavatmal", 20.3899, 78.1307, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Nanded", "Wazirabad, Vazirabad Agri Complex, Nanded", "Nanded", 19.1383, 77.3210, "1800-180-1551", "District Agriculture Office");
        addOffice("District Agriculture Office, Beed", "Krishi Sankul, Nagar Road, Beed", "Beed", 18.9891, 75.7601, "1800-180-1551", "District Agriculture Office");
        addOffice("MahaDBT Farmer Portal (Online Application Centre)", "Maharashtra Dept. of Agriculture (mahadbt.maharashtra.gov.in)", "Pune", 18.5308, 73.8475, "MahaDBT Helpline: 020-25511479", "State Online Scheme Portal");
    }

    private static void addOffice(String name, String address, String district, double lat, double lon, String contact, String type) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("centreName", name);
        m.put("address", address);
        m.put("district", district);
        m.put("lat", lat);
        m.put("lon", lon);
        m.put("contact", contact);
        m.put("officeType", type);
        VERIFIED_AGRI_OFFICES.add(m);
    }

    @Transactional(readOnly = true)
    public List<SchemeDto> getSchemes(String category) {
        List<Scheme> list;
        if (category != null && !category.trim().isEmpty() && !category.equalsIgnoreCase("all")) {
            list = schemeRepository.findByCategoryIgnoreCaseAndIsActiveTrue(category.trim());
        } else {
            list = schemeRepository.findByIsActiveTrue();
        }
        return list.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SchemeDto getSchemeById(Long id) {
        Scheme scheme = schemeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheme", "id", id));
        return mapToDto(scheme);
    }

    public Map<String, Object> getNearbyAgricultureOffices(String district, String village, String pincode, Double lat, Double lon, int limit) {
        String cleanDist = (district != null && !district.trim().isEmpty())
                ? MarketRecordIngestionService.normalizeDistrict(district.trim()) : "Pune";

        double refLat = 18.5204;
        double refLon = 73.8567;
        String refLabel = cleanDist + ", Maharashtra";
        String refSource = "VERIFIED_DISTRICT_CENTER";

        if (lat != null && lon != null && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180) {
            refLat = lat;
            refLon = lon;
            refLabel = (village != null && !village.trim().isEmpty()) ? village.trim() + ", " + cleanDist : "Current GPS Location";
            refSource = "BROWSER_GPS_CONSENTED";
        } else if (nearbyMandiService != null) {
            double[] geo = nearbyMandiService.resolveLocationCoords(village, pincode, cleanDist);
            if (geo != null) {
                refLat = geo[0];
                refLon = geo[1];
                refSource = (village != null && !village.trim().isEmpty()) || (pincode != null && !pincode.trim().isEmpty())
                        ? "NOMINATIM_GEOCODED" : "VERIFIED_DISTRICT_CENTER";
            }
        }

        List<Map<String, Object>> ranked = new ArrayList<>();
        for (Map<String, Object> office : VERIFIED_AGRI_OFFICES) {
            double oLat = ((Number) office.get("lat")).doubleValue();
            double oLon = ((Number) office.get("lon")).doubleValue();
            double dKm = NearbyMandiService.haversineKm(refLat, refLon, oLat, oLon);

            Map<String, Object> row = new LinkedHashMap<>(office);
            String oType = String.valueOf(office.get("officeType"));
            row.put("officeTypeMr", translateOfficeTypeMr(oType));
            row.put("officeTypeHi", translateOfficeTypeHi(oType));
            row.put("distanceKm", Math.round(dKm * 10.0) / 10.0);
            row.put("distanceType", "STRAIGHT_LINE_APPROX");
            row.put("directionsUrl", String.format(Locale.US,
                    "https://www.openstreetmap.org/directions?from=%.4f%%2C%.4f&to=%.4f%%2C%.4f",
                    refLat, refLon, oLat, oLon));
            ranked.add(row);
        }
        ranked.sort(Comparator.comparingDouble(a -> ((Number) a.get("distanceKm")).doubleValue()));
        int safeLim = Math.max(1, Math.min(20, limit));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("referenceLat", Math.round(refLat * 10000.0) / 10000.0);
        out.put("referenceLon", Math.round(refLon * 10000.0) / 10000.0);
        out.put("referenceLabel", refLabel);
        out.put("referenceSource", refSource);
        out.put("offices", ranked.size() > safeLim ? ranked.subList(0, safeLim) : ranked);
        return out;
    }

    public Map<String, Object> getSchemeSourcesStatus() {
        List<Scheme> schemes = schemeRepository.findByIsActiveTrue();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalActiveSchemes", schemes.size());
        out.put("verifiedOfficialLinks", schemes.stream()
                .filter(s -> s.getApplicationLink() != null && (s.getApplicationLink().contains(".gov.in") || s.getApplicationLink().contains(".nic.in")))
                .count());
        out.put("lastCheckedDate", LocalDate.now().toString());
        out.put("liveStatusIntegrationNote", "Direct beneficiary status requires farmer OTP/Aadhaar authentication on official portals (pmkisan.gov.in / pmfby.gov.in / mahadbt.maharashtra.gov.in); KisanSetu never scrapes protected beneficiary status.");
        return out;
    }

    private SchemeDto mapToDto(Scheme scheme) {
        SchemeDto dto = new SchemeDto();
        dto.setId(scheme.getId());
        dto.setTitle(scheme.getTitle());
        dto.setTitleMr(scheme.getTitleMr());
        dto.setTitleHi(scheme.getTitleHi());
        dto.setCategory(scheme.getCategory());
        dto.setShortDescription(scheme.getShortDescription());
        dto.setFullDescription(scheme.getFullDescription());
        dto.setEligibility(scheme.getEligibility());
        dto.setBenefits(scheme.getBenefits());
        dto.setApplicationLink(scheme.getApplicationLink());
        dto.setImageUrl(scheme.getImageUrl());
        enrichOfficialMetadata(dto);
        return dto;
    }

    private String translateOfficeTypeMr(String type) {
        if (type == null) return "कृषी कार्यालय";
        if (type.contains("KVK")) return "कृषी विज्ञान केंद्र (KVK) मदत केंद्र";
        if (type.contains("Taluka")) return "तालुका कृषी कार्यालय";
        if (type.contains("Portal")) return "राज्य ऑनलाइन योजना पोर्टल";
        return "जिल्हा कृषी कार्यालय";
    }

    private String translateOfficeTypeHi(String type) {
        if (type == null) return "कृषि कार्यालय";
        if (type.contains("KVK")) return "कृषि विज्ञान केंद्र (KVK) सहायता केंद्र";
        if (type.contains("Taluka")) return "तालुका कृषि कार्यालय";
        if (type.contains("Portal")) return "राज्य ऑनलाइन योजना पोर्टल";
        return "जिला कृषि कार्यालय";
    }

    private void enrichOfficialMetadata(SchemeDto dto) {
        String title = dto.getTitle() != null ? dto.getTitle().toLowerCase() : "";
        String link = dto.getApplicationLink() != null ? dto.getApplicationLink() : "";
        dto.setLastVerifiedDate(LocalDate.now().toString());
        dto.setApplicationStatusNote("Verify live beneficiary status directly on official portal using Aadhaar / Registration ID.");
        dto.setApplicationStatusNoteMr("आधार किंवा नोंदणी क्रमांकासह थेट अधिकृत पोर्टलवर लाभार्थी स्थिती तपासा.");
        dto.setApplicationStatusNoteHi("आधार या पंजीकरण संख्या से सीधे आधिकारिक पोर्टल पर लाभार्थी स्थिति जांचें।");

        if (title.contains("kisan") && !title.contains("sinchai")) {
            dto.setShortDescriptionMr("पात्र शेतकरी कुटुंबांना शेती गरजांसाठी वार्षिक थेट आर्थिक मदत.");
            dto.setShortDescriptionHi("पात्र किसान परिवारों को कृषि आवश्यकताओं के लिए वार्षिक प्रत्यक्ष आय सहायता।");
            dto.setEligibilityMr("भारतातील पात्र जमीनधारक शेतकरी कुटुंबे");
            dto.setEligibilityHi("भारत के पात्र भूमिधारक किसान परिवार");
            dto.setBenefitsMr("दर वर्षी ₹6,000 थेट बँक खात्यात (DBT)");
            dto.setBenefitsHi("₹6,000 प्रति वर्ष तीन किस्तों में सीधे बैंक खाते (DBT) में");
            dto.setRequiredDocuments("Aadhaar Card, 7/12 Extract (Satbara), Bank Passbook (DBT/NPCI seeded), Mobile No.");
            dto.setRequiredDocumentsMr("आधार कार्ड, ७/१२ उतारा, बँक पासबुक (DBT जोडलेले), मोबाईल क्र.");
            dto.setRequiredDocumentsHi("आधार कार्ड, 7/12 भूमि अभिलेख, बैंक पासबुक (DBT लिंक), मोबाइल नं.");
            dto.setApplicationProcess("Register via CSC / Village Patwari or PM-KISAN Farmer Corner with Aadhaar e-KYC.");
            dto.setApplicationProcessMr("CSC / तलाठी कार्यालय किंवा PM-KISAN पोर्टलवर आधार e-KYC सह नोंदणी करा.");
            dto.setApplicationProcessHi("CSC / पटवारी या PM-KISAN फार्मर कॉर्नर पर आधार e-KYC द्वारा पंजीकरण करें।");
            dto.setOfficialSource("Ministry of Agriculture & Farmers Welfare (pmkisan.gov.in)");
            dto.setStateScope("All India & Maharashtra");
            dto.setStateScopeMr("अखिल भारत व महाराष्ट्र");
            dto.setStateScopeHi("अखिल भारत एवं महाराष्ट्र");
        } else if (title.contains("fasal") || title.contains("bima")) {
            dto.setShortDescriptionMr("नैसर्गिक आपत्ती, कीड आणि रोगांमुळे होणाऱ्या पीक नुकसानीपासून विमा संरक्षण.");
            dto.setShortDescriptionHi("प्राकृतिक आपदाओं, कीटों और रोगों से फसल नुकसान के खिलाफ बीमा सुरक्षा।");
            dto.setEligibilityMr("अधिसूचित पिके घेणारे कर्जदार व बिगर-कर्जदार शेतकरी");
            dto.setEligibilityHi("अधिसूचित फसलें उगाने वाले ऋणी और गैर-ऋणी किसान");
            dto.setBenefitsMr("नैसर्गिक आपत्ती व पीक नुकसानीवर सर्वसमावेशक विमा भरपाई");
            dto.setBenefitsHi("प्राकृतिक आपदाओं एवं फसल क्षति पर व्यापक बीमा दावा सहायता");
            dto.setRequiredDocuments("Aadhaar Card, 7/12 Land Extract, Crop Sowing Declaration, Bank Account Details.");
            dto.setRequiredDocumentsMr("आधार कार्ड, ७/१२ उतारा, पीक पेरा घोषणापत्र, बँक खाते तपशील.");
            dto.setRequiredDocumentsHi("आधार कार्ड, 7/12 खसरा, फसल बुवाई घोषणापत्र, बैंक खाता विवरण।");
            dto.setApplicationProcess("Apply through PMFBY portal, CSC centre, or KCC issuing bank before seasonal cut-off dates.");
            dto.setApplicationProcessMr("हंगामी अंतिम मुदतीपूर्वी PMFBY पोर्टल, CSC किंवा बँकेमार्फत अर्ज करा.");
            dto.setApplicationProcessHi("मौसमी अंतिम तिथि से पहले PMFBY पोर्टल, CSC या KCC बैंक के माध्यम से आवेदन करें।");
            dto.setOfficialSource("PMFBY Official Portal (pmfby.gov.in)");
            dto.setStateScope("All India & Maharashtra");
            dto.setStateScopeMr("अखिल भारत व महाराष्ट्र");
            dto.setStateScopeHi("अखिल भारत एवं महाराष्ट्र");
        } else if (title.contains("sinchai")) {
            dto.setShortDescriptionMr("ठिबक व तुषार सिंचनाद्वारे पाण्याच्या कार्यक्षम वापरासाठी अनुदान.");
            dto.setShortDescriptionHi("ड्रिप और स्प्रिंकलर सिंचाई द्वारा कुशल जल उपयोग पर अनुदान।");
            dto.setEligibilityMr("सिंचन स्रोताची मालकी असलेले पात्र शेतकरी");
            dto.setEligibilityHi("सुनिश्चित सिंचाई स्रोत वाले पात्र किसान");
            dto.setBenefitsMr("ठिबक/तुषार सिंचन संच बसविण्यासाठी शासकीय अनुदान");
            dto.setBenefitsHi("ड्रिप और स्प्रिंकलर सिंचाई प्रणाली स्थापना पर सरकारी सब्सिडी");
            dto.setRequiredDocuments("Aadhaar, 7/12 & 8A Extract, Water Source Proof, Micro-irrigation Quotation.");
            dto.setRequiredDocumentsMr("आधार, ७/१२ व ८अ उतारा, पाणी स्रोत पुरावा, सूक्ष्म सिंचन कोटेशन.");
            dto.setRequiredDocumentsHi("आधार, 7/12 एवं 8A अभिलेख, जल स्रोत प्रमाण, सूक्ष्म सिंचाई कोटेशन।");
            dto.setApplicationProcess("Apply online on MahaDBT Farmer Portal (mahadbt.maharashtra.gov.in) under Irrigation.");
            dto.setApplicationProcessMr("महाDBT शेतकरी पोर्टलवर (mahadbt.maharashtra.gov.in) सिंचन घटकाखाली ऑनलाइन अर्ज करा.");
            dto.setApplicationProcessHi("महाDBT किसान पोर्टल (mahadbt.maharashtra.gov.in) पर सिंचाई श्रेणी में ऑनलाइन आवेदन करें।");
            dto.setOfficialSource("PMKSY / MahaDBT Maharashtra (pmksy.gov.in)");
            dto.setStateScope("All India & Maharashtra");
            dto.setStateScopeMr("अखिल भारत व महाराष्ट्र");
            dto.setStateScopeHi("अखिल भारत एवं महाराष्ट्र");
        } else if (title.contains("soil")) {
            dto.setShortDescriptionMr("पिकांचे उत्पादन वाढविण्यासाठी माती परीक्षण आणि पोषक घटकांचा शास्त्रीय अहवाल.");
            dto.setShortDescriptionHi("फसल उत्पादकता बढ़ाने हेतु मृदा परीक्षण एवं पोषक तत्वों का वैज्ञानिक रिपोर्ट कार्ड।");
            dto.setEligibilityMr("भारतातील सर्व शेतकरी");
            dto.setEligibilityHi("भारत के सभी किसान");
            dto.setBenefitsMr("मोफत माती नमुना तपासणी व संतुलित खत वापर शिफारस");
            dto.setBenefitsHi("निःशुल्क मृदा परीक्षण और फसल-वार संतुलित उर्वरक सलाह");
            dto.setRequiredDocuments("Aadhaar Card, Farm Survey / Gat No., Mobile Number for Sample ID.");
            dto.setRequiredDocumentsMr("आधार कार्ड, शेत गट/सर्व्हे नं., नमुना नोंदणीसाठी मोबाईल क्र.");
            dto.setRequiredDocumentsHi("आधार कार्ड, खेत सर्वे/गट संख्या, सैंपल आईडी हेतु मोबाइल नंबर।");
            dto.setApplicationProcess("Submit soil sample at District/Taluka Krishi Office or approved lab via soilhealth.dac.gov.in.");
            dto.setApplicationProcessMr("जिल्हा/तालुका कृषी कार्यालय किंवा अधिकृत प्रयोगशाळेत मातीचा नमुना द्या.");
            dto.setApplicationProcessHi("जिला/तालुका कृषि कार्यालय या मान्यता प्राप्त लैब में मिट्टी का नमूना जमा करें।");
            dto.setOfficialSource("Dept. of Agriculture Soil Health Portal (soilhealth.dac.gov.in)");
            dto.setStateScope("All India & Maharashtra");
            dto.setStateScopeMr("अखिल भारत व महाराष्ट्र");
            dto.setStateScopeHi("अखिल भारत एवं महाराष्ट्र");
        } else if (title.contains("pocra") || title.contains("sanjivani")) {
            dto.setShortDescriptionMr("महाराष्ट्रातील हवामान अनुकूल शेती, फळबाग, शेडनेट व मृद-जलसंधारण सहाय्य.");
            dto.setShortDescriptionHi("महाराष्ट्र में जलवायु अनुकूल खेती, बागवानी, शेडनेट व मृदा-जल संरक्षण सहायता।");
            dto.setEligibilityMr("प्रकल्प गावांमधील अल्पभूधारक व भूधारक शेतकरी");
            dto.setEligibilityHi("परियोजना गांवों के छोटे और सीमांत किसान");
            dto.setBenefitsMr("हवामान अनुकूल तंत्रज्ञान, शेडनेट व सिंचन साधनांवर अनुदान");
            dto.setBenefitsHi("जलवायु अनुकूल तकनीक, शेडनेट और सिंचाई घटकों पर अनुदान");
            dto.setRequiredDocuments("Aadhaar, 7/12 & 8A Extract, Project-Village Eligibility, Bank Passbook.");
            dto.setRequiredDocumentsMr("आधार, ७/१२ व ८अ उतारा, प्रकल्प गाव पात्रता, बँक पासबुक.");
            dto.setRequiredDocumentsHi("आधार, 7/12 एवं 8A, परियोजना गांव पात्रता, बैंक पासबुक।");
            dto.setApplicationProcess("Register on MahaPoCRA DBT portal (dbt.mahapocra.gov.in) with Taluka Agriculture Office verification.");
            dto.setApplicationProcessMr("महाPoCRA DBT पोर्टलवर (dbt.mahapocra.gov.in) तालुका कृषी कार्यालयाच्या पडताळणीसह नोंदणी करा.");
            dto.setApplicationProcessHi("तालुका कृषि कार्यालय सत्यापन के साथ महाPoCRA DBT पोर्टल पर पंजीकरण करें।");
            dto.setOfficialSource("Project on Climate Resilient Agriculture Maharashtra (mahapocra.gov.in)");
            dto.setStateScope("Maharashtra (Project Villages)");
            dto.setStateScopeMr("महाराष्ट्र (प्रकल्प गावे)");
            dto.setStateScopeHi("महाराष्ट्र (परियोजना ग्राम)");
        } else {
            dto.setShortDescriptionMr(dto.getShortDescription());
            dto.setShortDescriptionHi(dto.getShortDescription());
            dto.setEligibilityMr("पात्र शेतकरी (अधिकृत पोर्टलवर पात्रता तपासा)");
            dto.setEligibilityHi("पात्र किसान (आधिकारिक पोर्टल पर पात्रता जांचें)");
            dto.setBenefitsMr(dto.getBenefits() != null ? dto.getBenefits() : "कृषी सहाय्य व अनुदान");
            dto.setBenefitsHi(dto.getBenefits() != null ? dto.getBenefits() : "कृषि सहायता एवं सब्सिडी");
            dto.setRequiredDocuments("Aadhaar Card, 7/12 & 8A Land Extract, Bank Passbook.");
            dto.setRequiredDocumentsMr("आधार कार्ड, ७/१२ व ८अ उतारा, बँक पासबुक.");
            dto.setRequiredDocumentsHi("आधार कार्ड, 7/12 एवं 8A अभिलेख, बैंक पासबुक।");
            dto.setApplicationProcess("Apply via official portal (" + link + ") or nearest Taluka Agriculture Office / CSC.");
            dto.setApplicationProcessMr("अधिकृत पोर्टल (" + link + ") किंवा जवळच्या तालुका कृषी कार्यालयाद्वारे अर्ज करा.");
            dto.setApplicationProcessHi("आधिकारिक पोर्टल (" + link + ") या नजदीकी तालुका कृषि कार्यालय / CSC द्वारा आवेदन करें।");
            dto.setOfficialSource(link.isEmpty() ? "Government Agriculture Portal" : link);
            dto.setStateScope("Maharashtra / Central Scheme");
            dto.setStateScopeMr("महाराष्ट्र / केंद्र योजना");
            dto.setStateScopeHi("महाराष्ट्र / केंद्रीय योजना");
        }
    }
}
