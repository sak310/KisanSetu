package com.kisansetu.service;

import com.kisansetu.entity.*;
import com.kisansetu.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Idempotent database seeder for 550 unique DEMO/TEST Maharashtrian farmer accounts
 * (`farmer001` .. `farmer250` preserved + 300 additional `farmer251` .. `farmer550` with repeated 15-crop combinations),
 * each with verified Maharashtra district/taluka data, realistic agricultural profile,
 * 2 current crops (1,100 total), and 3-4 previous crops (~1,925 total).
 * Never overwrites genuine farmer accounts and never duplicates records on restart.
 */
@Service
public class DemoFarmerSeederService {

    private static final Logger log = LoggerFactory.getLogger(DemoFarmerSeederService.class);
    public static final int TARGET_DEMO_FARMERS = 550;
    public static final String COMMON_DEMO_PASSWORD = "farmer123";
    private static final DateTimeFormatter MONTH_YR_FMT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private FarmerPreviousCropRepository previousCropRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private static final List<String> VERIFIED_150_MAHARASHTRIAN_NAMES = Collections.unmodifiableList(Arrays.asList(
            "Rahul Patil", "Suresh Jadhav", "Sunita Pawar", "Mahesh Shinde", "Savita Gaikwad",
            "Ganesh More", "Priya Deshmukh", "Nitin Chavan", "Ashok Bhosale", "Vaishali Kadam",
            "Sachin Kulkarni", "Rajesh Deshpande", "Kavita Joshi", "Prakash Sawant", "Meena Salunkhe",
            "Vikram Thorat", "Anjali Kale", "Santosh Jagtap", "Rekha Mane", "Sanjay Nikam",
            "Deepak Sonawane", "Pallavi Babar", "Amol Raut", "Swati Panchal", "Pravin Dhumal",
            "Snehal Wagh", "Rohan Gawande", "Pooja Bansode", "Dnyaneshwar Nimbalkar", "Mangal Mahajan",
            "Tukaram Chaudhari", "Usha Patwardhan", "Pandurang Apte", "Archana Phadke", "Vitthal Gokhale",
            "Kalpana Suryawanshi", "Balasaheb Waghmare", "Manisha Ingale", "Sudhir Kamble", "Jayashri Lokhande",
            "Milind Mali", "Lata Bhandari", "Tushar Kshirsagar", "Shubhangi Dabhade", "Kishor Ghatge",
            "Rohini Nalawade", "Hemant Khot", "Vandana Tambe", "Avinash Borkar", "Nanda Shelke",
            "Dattatray Deshmukh", "Sujata Patil", "Nilesh Jadhav", "Rupali Pawar", "Yogesh Shinde",
            "Sarika Gaikwad", "Harish More", "Chitra Chavan", "Ajit Bhosale", "Neha Kadam",
            "Pankaj Kulkarni", "Shraddha Deshpande", "Shrikant Joshi", "Varsha Sawant", "Swapnil Salunkhe",
            "Madhuri Thorat", "Omkar Kale", "Aarti Jagtap", "Akash Mane", "Priyanka Nikam",
            "Kiran Sonawane", "Pratibha Babar", "Abhijit Raut", "Seema Panchal", "Vinod Dhumal",
            "Sangeeta Wagh", "Prashant Gawande", "Alka Bansode", "Gaurav Nimbalkar", "Bhavna Mahajan",
            "Sagar Chaudhari", "Minal Patwardhan", "Ranjit Apte", "Shilpa Phadke", "Shantaram Gokhale",
            "Surekha Suryawanshi", "Govind Waghmare", "Pushpa Ingale", "Eknath Kamble", "Ratna Lokhande",
            "Bhausaheb Mali", "Kunda Bhandari", "Babasaheb Kshirsagar", "Shakuntala Dabhade", "Haribhau Ghatge",
            "Vimal Nalawade", "Madhav Khot", "Nirmala Tambe", "Narayan Borkar", "Sulochana Shelke",
            "Vasantrao Patil", "Indira Jadhav", "Shivaji Pawar", "Anusaya Shinde", "Babanrao Gaikwad",
            "Kusum More", "Subhash Deshmukh", "Leela Chavan", "Laxman Bhosale", "Geeta Kadam",
            "Mohan Kulkarni", "Suman Deshpande", "Dilip Joshi", "Ranjana Sawant", "Arun Salunkhe",
            "Padmini Thorat", "Ravindra Kale", "Aparna Jagtap", "Vijay Mane", "Reshma Nikam",
            "Anant Sonawane", "Nandini Babar", "Chetan Raut", "Bhagyashri Panchal", "Nikhil Dhumal",
            "Tejaswini Wagh", "Mayur Gawande", "Komal Bansode", "Sandeep Nimbalkar", "Dipali Mahajan",
            "Umesh Chaudhari", "Sonali Patwardhan", "Vaibhav Apte", "Sheetal Phadke", "Chintamani Gokhale",
            "Vidya Suryawanshi", "Suhas Waghmare", "Asha Ingale", "Pradeep Kamble", "Hemlata Lokhande",
            "Kailas Mali", "Yogita Bhandari", "Mandar Kshirsagar", "Rajashri Dabhade", "Makarand Ghatge",
            "Supriya Nalawade", "Hanumant Khot", "Vrushali Tambe", "Datta Borkar", "Smita Shelke",
            // Batch 2 (farmer151 .. farmer250): 100 additional unique realistic Maharashtrian names
            "Siddharth Bhalerao", "Tanvi Bhalerao", "Aditya Mhaske", "Sayali Mhaske", "Prasad Zambre",
            "Madhura Zambre", "Hrishikesh Takale", "Amruta Takale", "Ninad Dhage", "Ketaki Dhage",
            "Shubham Barve", "Gauri Barve", "Vivek Sardesai", "Prajakta Sardesai", "Kaustubh Vaidya",
            "Asmita Vaidya", "Tejas Karandikar", "Manjusha Karandikar", "Sharad Bapat", "Sunanda Bapat",
            "Devendra Sathe", "Revati Sathe", "Sumit Paranjape", "Kalyani Paranjape", "Sameer Kharat",
            "Sneha Kharat", "Sujit Adhav", "Vrinda Adhav", "Aniruddha Sonone", "Vaidehi Sonone",
            "Parag Shirke", "Shruti Shirke", "Girish Gadkari", "Meenakshi Gadkari", "Mangesh Borse",
            "Archita Borse", "Harshad Aher", "Sonam Aher", "Kedar Thakare", "Pranjal Thakare",
            "Nachiket Shelar", "Swarali Shelar", "Chaitanya Kakade", "Arundhati Kakade", "Yashwant Ghorpade",
            "Mugdha Ghorpade", "Kaushik Taware", "Sharvari Taware", "Sudhakar Kumbhar", "Bharti Kumbhar",
            "Prabhakar Sutar", "Chaya Sutar", "Vikas Pardeshi", "Sushama Pardeshi", "Jagdish Dhoble",
            "Urmila Dhoble", "Raghunath Mankar", "Alpana Mankar", "Damodar Rane", "Rajani Rane",
            "Bhaskar Chitale", "Shobha Chitale", "Gangadhar Nene", "Nalini Nene", "Dinkar Ogale",
            "Lakshmi Ogale", "Sopan Pote", "Vasundhara Pote", "Ramdas Zagade", "Anagha Zagade",
            "Namdev Kokate", "Pournima Kokate", "Shashikant Phalke", "Devika Phalke", "Bhalchandra Gavate",
            "Sadhana Gavate", "Murlidhar Shirole", "Kaveri Shirole", "Trimbak Mundhe", "Shalini Mundhe",
            "Keshav Dandekar", "Indumati Dandekar", "Ankush Bendke", "Nivedita Bendke", "Sushant Pise",
            "Manasi Pise", "Shailesh Dhole", "Rutuja Dhole", "Dinesh Lonkar", "Aditi Lonkar",
            "Kunal Ranade", "Apurva Ranade", "Onkar Gunjal", "Janaki Gunjal", "Sanket Wankhede",
            "Radhika Wankhede", "Atul Desai", "Shweta Desai", "Yuvraj Gawli", "Aishwarya Gawli",
            // Batch 3 (farmer251 .. farmer550): 300 additional unique realistic Maharashtrian names
            "Aarav Kendre", "Aarti Gadgil", "Abhay Karmarkar", "Abha Deodhar", "Abhishek Gavaskar",
            "Ahilya Tulpule", "Adinath Bhatkhande", "Aishani Tilak", "Ajinkya Chapekar", "Akanksha Agarkar",
            "Akshay Phadnavis", "Alka Peshwe", "Alok Kamat", "Ananya Naik", "Amey Prabhu",
            "Anandi Shenoy", "Amrut Pai", "Ankita Bhandarkar", "Anirudh Palkar", "Annapurna Mohite",
            "Arjun Shirodkar", "Anuja Karkare", "Arvind Marathe", "Anupama Soman", "Ashish Kelkar",
            "Anuradha Athawale", "Atharva Bhat", "Anushka Chitnis", "Avadhut Dixit", "Archana Gupte",
            "Balaji Hegde", "Arpita Inamdar", "Balwant Joglekar", "Aruna Kanhere", "Bhagwan Limaye",
            "Arundhati Mardhekar", "Bharat Natu", "Ashalata Oka", "Chandan Pendharkar", "Ashwini Raje",
            "Charudatta Sahasrabuddhe", "Asmita Tamhane", "Chirag Upadhye", "Avani Vartak", "Dattatreya Wagle",
            "Avantika Dandavate", "Deepesh Bendre", "Babita Phatak", "Dhananjay Sabnis", "Bhagwati Kendre",
            "Dheeraj Gadgil", "Bhairavi Karmarkar", "Digambar Deodhar", "Bharati Gavaskar", "Diwakar Tulpule",
            "Bhargavi Bhatkhande", "Durgesh Tilak", "Bhavika Chapekar", "Gajanan Agarkar", "Bhavana Phadnavis",
            "Gautam Peshwe", "Chaitali Kamat", "Giridhar Naik", "Champa Prabhu", "Gopal Shenoy",
            "Chandana Pai", "Govardhan Bhandarkar", "Chandrika Palkar", "Hemchandra Mohite", "Charulata Shirodkar",
            "Indrajit Karkare", "Charvi Marathe", "Ishwar Soman", "Chitra Kelkar", "Janardan Athawale",
            "Damayanti Bhat", "Jayant Chitnis", "Darshana Dixit", "Jitendra Gupte", "Deepa Hegde",
            "Kamlakar Inamdar", "Deepika Joglekar", "Kapil Kanhere", "Devayani Limaye", "Kartik Mardhekar",
            "Dhanashri Natu", "Kedar Oka", "Dharitri Pendharkar", "Kshiteej Raje", "Dhruvi Sahasrabuddhe",
            "Kuldip Tamhane", "Diksha Upadhye", "Lakshmikant Vartak", "Divya Wagle", "Lalit Dandavate",
            "Durga Bendre", "Madhukar Phatak", "Ekta Sabnis", "Mahendra Kendre", "Gargi Gadgil",
            "Manik Karmarkar", "Gauri Deodhar", "Manoj Gavaskar", "Gayatri Tulpule", "Mayuresh Bhatkhande",
            "Geetanjali Tilak", "Moreshwar Chapekar", "Girija Agarkar", "Nagnath Phadnavis", "Godavari Peshwe",
            "Nandkishor Kamat", "Hansa Naik", "Narendra Prabhu", "Harsha Shenoy", "Navnath Pai",
            "Harshada Bhandarkar", "Neeraj Palkar", "Heena Mohite", "Nilkanth Shirodkar", "Hemangi Karkare",
            "Niraj Marathe", "Himani Soman", "Omprakash Kelkar", "Ira Athawale", "Padmakar Bhat",
            "Isha Chitnis", "Paramanand Dixit", "Ishani Gupte", "Parashuram Hegde", "Ishwari Inamdar",
            "Pradip Joglekar", "Jagruti Kanhere", "Prafulla Limaye", "Janhavi Mardhekar", "Prajwal Natu",
            "Jaya Oka", "Pranav Pendharkar", "Jayanti Raje", "Pratap Sahasrabuddhe", "Jeevika Tamhane",
            "Pratik Upadhye", "Jui Vartak", "Premnath Wagle", "Jyoti Dandavate", "Pushkar Bendre",
            "Jyotsna Phatak", "Raghav Sabnis", "Kajal Kendre", "Rajaram Gadgil", "Kalindi Karmarkar",
            "Rajendra Deodhar", "Kalpita Gavaskar", "Rajiv Tulpule", "Kamakshi Bhatkhande", "Rajkumar Tilak",
            "Kamala Chapekar", "Rakesh Agarkar", "Kamini Phadnavis", "Ramakant Peshwe", "Kanchan Kamat",
            "Ramchandra Naik", "Kanta Prabhu", "Ramkrishna Shenoy", "Karishma Pai", "Ravikant Bhandarkar",
            "Karuna Palkar", "Rohit Mohite", "Kashmira Shirodkar", "Roshan Karkare", "Kasturi Marathe",
            "Rudra Soman", "Katyayani Kelkar", "Rushikesh Athawale", "Kaveri Bhat", "Sadanand Chitnis",
            "Kavita Dixit", "Sahadev Gupte", "Khyati Hegde", "Sahil Inamdar", "Kimaya Joglekar",
            "Sainath Kanhere", "Kirti Limaye", "Sakharam Mardhekar", "Kishori Natu", "Salil Oka",
            "Komal Pendharkar", "Samadhan Raje", "Kumud Sahasrabuddhe", "Sambhaji Tamhane", "Kumudini Upadhye",
            "Samrat Vartak", "Kunda Wagle", "Sandip Dandavate", "Kunjal Bendre", "Sankalp Phatak",
            "Lalita Sabnis", "Santaji Kendre", "Lata Gadgil", "Sarang Karmarkar", "Lavanya Deodhar",
            "Sarvesh Gavaskar", "Leelavati Tulpule", "Satish Bhatkhande", "Lekha Tilak", "Satyajit Chapekar",
            "Lipika Agarkar", "Satyawan Phadnavis", "Lopamudra Peshwe", "Saurabh Kamat", "Madhavi Naik",
            "Shankar Prabhu", "Madhulika Shenoy", "Shantanu Pai", "Mahalaxmi Bhandarkar", "Shashank Palkar",
            "Maithili Mohite", "Shekhar Shirodkar", "Malati Karkare", "Shirish Marathe", "Malavika Soman",
            "Shivdas Kelkar", "Mallika Athawale", "Shivkumar Bhat", "Manasvi Chitnis", "Shreedhar Dixit",
            "Mandira Gupte", "Shreepad Hegde", "Mangala Inamdar", "Shrikrishna Joglekar", "Manjari Kanhere",
            "Shrinivas Limaye", "Manjula Mardhekar", "Shriram Natu", "Manorama Oka", "Shubhankar Pendharkar",
            "Mansi Raje", "Siddhant Sahasrabuddhe", "Maya Tamhane", "Soham Upadhye", "Mayuri Vartak",
            "Somnath Wagle", "Medha Dandavate", "Subodh Bendre", "Meenakshi Phatak", "Sudam Sabnis",
            "Meera Kendre", "Sudarshan Gadgil", "Meghana Karmarkar", "Sudeep Deodhar", "Mitali Gavaskar",
            "Sukhdev Tulpule", "Mohini Bhatkhande", "Sumant Tilak", "Monali Chapekar", "Sumeet Agarkar",
            "Mrunal Phadnavis", "Sundar Peshwe", "Mrunmayee Kamat", "Suneel Naik", "Mugdha Prabhu",
            "Suraj Shenoy", "Mukta Pai", "Suryakant Bhandarkar", "Naina Palkar", "Sushil Mohite",
            "Nalini Shirodkar", "Tanaji Karkare", "Namrata Marathe", "Tarak Soman", "Nanda Kelkar",
            "Tejas Athawale", "Nandini Bhat", "Tulsidas Chitnis", "Narmada Dixit", "Uday Gupte",
            "Nayana Hegde", "Udayan Inamdar", "Neela Joglekar", "Uddhav Kanhere", "Neelam Limaye",
            "Upendra Mardhekar", "Neelima Natu", "Uttam Oka", "Neeta Pendharkar", "Vaman Raje",
            "Neha Sahasrabuddhe", "Varad Tamhane", "Nidhi Upadhye", "Vasant Vartak", "Niharika Wagle",
            "Vasudev Dandavate", "Nikita Bendre", "Vedant Phatak", "Nilambari Sabnis", "Venkatesh Kendre",
            "Nimisha Gadgil", "Vidyadhar Karmarkar", "Nirmala Deodhar", "Vilas Gavaskar", "Nisha Tulpule"
    ));

    private static final List<String> MASTER_15_CROPS = Collections.unmodifiableList(Arrays.asList(
            "Onion", "Soybean", "Cotton", "Tomato", "Sugarcane",
            "Wheat", "Rice", "Maize", "Gram", "Tur / Arhar",
            "Groundnut", "Jowar", "Bajra", "Potato", "Chili"
    ));

    // Repeated two-crop combinations for Batch 3 (farmer251 .. farmer550) covering all 15 specified crops
    private static final List<String[]> REPEATED_15_CROP_COMBINATIONS = Collections.unmodifiableList(Arrays.asList(
            new String[]{"Onion", "Soybean"},
            new String[]{"Cotton", "Soybean"},
            new String[]{"Tomato", "Onion"},
            new String[]{"Sugarcane", "Wheat"},
            new String[]{"Maize", "Gram"},
            new String[]{"Tur / Arhar", "Soybean"},
            new String[]{"Groundnut", "Cotton"},
            new String[]{"Rice", "Maize"},
            new String[]{"Onion", "Tomato"},
            new String[]{"Jowar", "Bajra"},
            new String[]{"Potato", "Wheat"},
            new String[]{"Chili", "Cotton"},
            new String[]{"Onion", "Potato"},
            new String[]{"Soybean", "Chili"},
            new String[]{"Groundnut", "Jowar"}
    ));

    // Verified district+taluka -> authentic APMC town/village name from Maharashtra APMC directory (zero invented locations)
    private static final Map<String, String> VERIFIED_TALUKA_TOWNS = new HashMap<>();
    static {
        VERIFIED_TALUKA_TOWNS.put("pune|ambegaon", "Manchar");
        VERIFIED_TALUKA_TOWNS.put("pune|khed", "Chakan");
        VERIFIED_TALUKA_TOWNS.put("nashik|niphad", "Lasalgaon");
        VERIFIED_TALUKA_TOWNS.put("solapur|malshiras", "Akluj");
        VERIFIED_TALUKA_TOWNS.put("satara|khandala", "Lonand");
        VERIFIED_TALUKA_TOWNS.put("kolhapur|hatkanangle", "Ichalkaranji");
        VERIFIED_TALUKA_TOWNS.put("osmanabad|omerga", "Murum");
    }

    private static class CropVarietySpec {
        final String cropName;
        final List<String> varieties;
        final List<String> seasons;
        final int durationDays;
        final double yieldPerAcreMin;
        final double yieldPerAcreMax;

        CropVarietySpec(String cropName, int durationDays, double yMin, double yMax,
                        List<String> varieties, List<String> seasons) {
            this.cropName = cropName;
            this.durationDays = durationDays;
            this.yieldPerAcreMin = yMin;
            this.yieldPerAcreMax = yMax;
            this.varieties = varieties;
            this.seasons = seasons;
        }
    }

    private static final Map<String, CropVarietySpec> SUPPORTED_CROPS = new LinkedHashMap<>();
    static {
        addCrop("Onion", 120, 72, 108, Arrays.asList("Bhima Super", "N-53", "Agrifound Dark Red", "Bhima Kiran"), Arrays.asList("Rabi", "Kharif"));
        addCrop("Tomato", 90, 105, 160, Arrays.asList("Pusa Ruby", "Abhinav", "Arka Vikas", "Vaishali"), Arrays.asList("Rabi", "Kharif", "Summer"));
        addCrop("Potato", 95, 70, 105, Arrays.asList("Kufri Jyoti", "Kufri Pukhraj", "Kufri Sindhuri"), Arrays.asList("Rabi", "Kharif"));
        addCrop("Soybean", 100, 8, 13, Arrays.asList("JS-335", "MAUS-71", "JS-9305", "Phule Agrani"), Collections.singletonList("Kharif"));
        addCrop("Cotton", 160, 9, 14, Arrays.asList("Rasi-659", "Ajit-155", "PKV-Rajat", "Ajeet-199"), Collections.singletonList("Kharif"));
        addCrop("Sugarcane", 330, 340, 480, Arrays.asList("Co-86032", "CoM-0265", "Co-94012"), Arrays.asList("Kharif", "Rabi"));
        addCrop("Maize", 105, 16, 24, Arrays.asList("Deccan-103", "Rajarshi", "African Tall", "NK-6240"), Arrays.asList("Kharif", "Rabi"));
        addCrop("Wheat", 115, 14, 21, Arrays.asList("Lokwan", "HD-2189", "NIAW-301 (Trimbak)", "Tapovan"), Collections.singletonList("Rabi"));
        addCrop("Rice", 125, 16, 24, Arrays.asList("Indrayani", "Ratna", "Karjat-3", "PKV-HMT"), Collections.singletonList("Kharif"));
        addCrop("Jowar", 110, 10, 16, Arrays.asList("Maldandi M-35-1", "Phule Vasudha", "CSH-14", "Phule Revati"), Arrays.asList("Rabi", "Kharif"));
        addCrop("Bajra", 90, 9, 15, Arrays.asList("Shraddha", "Saburi", "Dhanshakti", "Mahyco-204"), Collections.singletonList("Kharif"));
        addCrop("Gram", 110, 7, 11, Arrays.asList("Digvijay", "Vijay", "Jaki-9218", "Vishal"), Collections.singletonList("Rabi"));
        addCrop("Tur / Arhar", 150, 7, 11, Arrays.asList("BSMR-736", "BSMR-853", "Vipula", "BDN-711"), Collections.singletonList("Kharif"));
        addCrop("Chili", 130, 34, 52, Arrays.asList("Byadgi", "Phule Jyoti", "Tejaswini", "Jwala"), Arrays.asList("Kharif", "Summer"));
        addCrop("Groundnut", 110, 9, 14, Arrays.asList("Phule Pragati (JL-24)", "TAG-24", "SB-XI", "KDG-128"), Arrays.asList("Kharif", "Summer"));
        addCrop("Brinjal", 110, 85, 130, Arrays.asList("Manjari Gota", "Krishna", "Phule Arjun", "Pusa Purple"), Arrays.asList("Kharif", "Rabi"));
        addCrop("Cabbage", 85, 95, 140, Arrays.asList("Golden Acre", "Green Express", "Saint"), Collections.singletonList("Rabi"));
        addCrop("Cauliflower", 90, 85, 125, Arrays.asList("Snowball-16", "Pusa Deepali", "Megha"), Collections.singletonList("Rabi"));
    }

    private static void addCrop(String name, int days, double yMin, double yMax, List<String> varieties, List<String> seasons) {
        String std = CropTaxonomyCatalog.standardizeCropName(name);
        SUPPORTED_CROPS.put(std, new CropVarietySpec(std, days, yMin, yMax, varieties, seasons));
    }

    /**
     * Seeds or repairs the 250 demo farmer accounts (`farmer001`..`farmer250`) idempotently.
     * Pre-computes validation and password hash outside DB write transactions to avoid holding Hikari connections.
     */
    public void seedDemoFarmersIfNeeded() {
        Set<String> genuineExistingNames = new HashSet<>();
        for (User existingUser : userRepository.findAll()) {
            if (!Boolean.TRUE.equals(existingUser.getIsDemo()) && existingUser.getFullName() != null) {
                genuineExistingNames.add(existingUser.getFullName().trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT));
            }
        }
        List<String> validatedNames = validateUniqueNames(genuineExistingNames);
        List<MaharashtraGeoCatalog.DistrictInfo> districts = buildDistrictPool();
        if (districts.isEmpty()) {
            log.warn("DemoFarmerSeederService skipped: no Maharashtra districts in catalog.");
            return;
        }

        // Quick idempotency check: if farmer001..farmer250 already exist, avoid hashing BCrypt unnecessarily
        long existingDemoCount = 0;
        for (int i = 1; i <= TARGET_DEMO_FARMERS; i++) {
            if (userRepository.existsByUsername(String.format("farmer%03d", i))) {
                existingDemoCount++;
            }
        }

        // Pre-compute BCrypt password outside any DB transaction so Hikari connections stay brief
        final String preHashedDemoPwd = existingDemoCount < TARGET_DEMO_FARMERS
                ? passwordEncoder.encode(COMMON_DEMO_PASSWORD)
                : null;

        int createdUsers = 0;
        int repairedFarms = 0;
        int addedCurrent = 0;
        int addedPrevious = 0;
        final int batchSize = 25;
        for (int start = 0; start < TARGET_DEMO_FARMERS; start += batchSize) {
            final int batchStart = start;
            final int batchEnd = Math.min(start + batchSize, TARGET_DEMO_FARMERS);
            int[] batchStats = transactionTemplate.execute(status ->
                    runSeedTransaction(validatedNames, districts, preHashedDemoPwd, batchStart, batchEnd));
            if (batchStats != null) {
                createdUsers += batchStats[0];
                repairedFarms += batchStats[1];
                addedCurrent += batchStats[2];
                addedPrevious += batchStats[3];
            }
        }
        log.info("DemoFarmerSeederService verified/seeded {} demo farmers (createdUsers={}, repairedFarms={}, addedCurrentCrops={}, addedPreviousCrops={}).",
                TARGET_DEMO_FARMERS, createdUsers, repairedFarms, addedCurrent, addedPrevious);
    }

    private int[] runSeedTransaction(
            List<String> uniqueNames,
            List<MaharashtraGeoCatalog.DistrictInfo> districts,
            String fallbackEncodedPassword,
            int startIdx,
            int endIdx) {

        int createdUsers = 0;
        int repairedFarms = 0;
        int addedCurrent = 0;
        int addedPrevious = 0;

        LocalDate today = LocalDate.now();
        List<String> allSupportedCropKeys = new ArrayList<>(SUPPORTED_CROPS.keySet());
        List<String> soilTypes = Arrays.asList("Black", "Red", "Alluvial", "Sandy", "Clay");
        List<String> fertLevels = Arrays.asList("Medium", "High", "Low");
        List<String> irrMethods = Arrays.asList("Drip", "Sprinkler", "Canal", "Borewell", "Rain-fed");
        List<String> waterSources = Arrays.asList("Open Well", "Borewell", "Canal", "Farm Pond", "River Lift");
        List<String> methods = Arrays.asList("Modern", "Traditional", "Organic", "Natural");
        List<String> growthStages = Arrays.asList("SOWN", "GROWING", "FLOWERING", "FRUITING", "HARVESTING");
        List<String> languages = Arrays.asList("mr", "en", "hi");
        List<String> irrCycles = Arrays.asList("Every 2 Days", "Every 4 Days", "Weekly", "Every 5 Days");

        for (int idx = startIdx; idx < endIdx; idx++) {
            int seq = idx + 1;
            String username = String.format("farmer%03d", seq);
            String fullName = uniqueNames.get(idx);

            Optional<User> existingUserOpt = userRepository.findByUsername(username);
            User user;
            Farmer farmer;

            if (existingUserOpt.isPresent()) {
                user = existingUserOpt.get();
                // Strict safety guard: never overwrite genuine user accounts
                if (!Boolean.TRUE.equals(user.getIsDemo())) {
                    continue;
                }
                if (!fullName.equals(user.getFullName())) {
                    user.setFullName(fullName);
                    user = userRepository.save(user);
                }
                farmer = farmerRepository.findByUserId(user.getId()).orElse(null);
                if (farmer == null) {
                    MaharashtraGeoCatalog.DistrictInfo d = districts.get(idx % districts.size());
                    String taluka = d.talukas.get((idx / districts.size()) % d.talukas.size());
                    String village = resolveVerifiedLocation(d.canonicalName, taluka);
                    farmer = new Farmer(user, d.canonicalName, taluka, village);
                    farmer.setState("Maharashtra");
                    farmer.setIsDemo(true);
                    farmer.setCreatedAt(user.getCreatedAt() != null ? user.getCreatedAt() : LocalDateTime.now().minusDays((seq % 45) + 1L));
                    farmer = farmerRepository.save(farmer);
                }
            } else {
                MaharashtraGeoCatalog.DistrictInfo d = districts.get(idx % districts.size());
                String taluka = d.talukas.get((idx / districts.size()) % d.talukas.size());
                String village = resolveVerifiedLocation(d.canonicalName, taluka);

                String mobile = allocateUniqueDemoMobile(seq);
                String email = String.format("farmer%03d@demo.kisansetu.in", seq);
                LocalDateTime regTs = LocalDateTime.now()
                        .minusDays((seq * 37L) % 60L + 1L)
                        .minusHours((seq * 7L) % 18L);

                user = new User(
                        username,
                        fallbackEncodedPassword != null ? fallbackEncodedPassword : passwordEncoder.encode(COMMON_DEMO_PASSWORD),
                        fullName,
                        mobile,
                        "FARMER"
                );
                user.setEmail(userRepository.existsByEmailIgnoreCase(email) ? null : email);
                user.setActive(true);
                user.setIsDemo(true);
                user.setCreatedAt(regTs);
                user.setUpdatedAt(regTs);
                user = userRepository.save(user);
                createdUsers++;

                farmer = new Farmer(user, d.canonicalName, taluka, village);
                farmer.setState("Maharashtra");
                farmer.setPreferredLanguage(languages.get(idx % languages.size()));
                farmer.setAge(25 + ((idx * 7) % 38));
                farmer.setIsDemo(true);
                farmer.setCreatedAt(regTs);
                farmer.setUpdatedAt(regTs);
                farmer = farmerRepository.save(farmer);
            }

            // Ensure Farm exists
            String district = farmer.getDistrict();
            String taluka = farmer.getTaluka();
            String village = farmer.getVillage();

            List<String> districtCrops = selectRegionallySuitableCrops(district, allSupportedCropKeys, idx);
            String crop1Key;
            String crop2Key;
            List<String> historyPool;
            if (idx >= 250) {
                String[] pair = REPEATED_15_CROP_COMBINATIONS.get((idx - 250) % REPEATED_15_CROP_COMBINATIONS.size());
                crop1Key = pair[0];
                crop2Key = pair[1];
                historyPool = build15CropRotationPool(crop1Key, crop2Key, idx);
            } else {
                crop1Key = districtCrops.get(0);
                crop2Key = districtCrops.get(1);
                historyPool = districtCrops;
            }

            Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);
            if (farm == null) {
                farm = new Farm();
                farm.setFarmer(farmer);
                farm.setFarmName(fullName + " Krishi Farm");

                boolean useHectare = (idx % 5 == 0);
                String unit = useHectare ? "HECTARE" : "ACRE";
                double totalArea = useHectare
                        ? round2(1.0 + ((idx * 3) % 35) * 0.1)   // 1.0 to 4.4 Ha
                        : round2(2.0 + ((idx * 7) % 95) * 0.1);  // 2.0 to 11.4 Acres
                double cultArea = round2(totalArea * (0.82 + (idx % 4) * 0.04));
                if (cultArea > totalArea) cultArea = totalArea;

                String irrMethod = pickRegionalIrrigation(district, irrMethods, idx);
                double irrRatio = "Rain-fed".equalsIgnoreCase(irrMethod) ? 0.0
                        : ("Drip".equalsIgnoreCase(irrMethod) ? 0.85 : 0.65);
                double irrArea = round2(totalArea * irrRatio);
                double rainArea = round2(Math.max(0.0, totalArea - irrArea));

                String soil = pickRegionalSoil(district, soilTypes, idx);
                String fert = fertLevels.get(idx % fertLevels.size());
                String waterAvail = "Rain-fed".equalsIgnoreCase(irrMethod) ? "Low" : (idx % 3 == 0 ? "High" : "Medium");
                String method = methods.get(idx % methods.size());
                int expYears = 3 + ((idx * 5) % 32);

                farm.setLandUnit(unit);
                farm.setTotalArea(totalArea);
                farm.setCultivatedArea(cultArea);
                farm.setIrrigatedArea(irrArea);
                farm.setRainfedArea(rainArea);
                farm.setOwnershipType(idx % 6 == 0 ? "Leased" : "Owned");
                farm.setLandType("Agricultural Land");
                farm.setSoilType(soil);
                farm.setSoilFertility(fert);
                farm.setSoilPh(round2(6.2 + (idx % 16) * 0.1));
                farm.setLandSlope(idx % 4 == 0 ? "Gentle" : "Flat");
                farm.setIrrigationType(irrMethod);
                farm.setWaterAvailability(waterAvail);
                farm.setWaterSource(waterSources.get(idx % waterSources.size()));
                farm.setIrrigationCycles(irrCycles.get(idx % irrCycles.size()));
                farm.setCurrentCrops(crop1Key + ", " + crop2Key);
                // Keep confirmed plan flag FALSE on demo farms so demo data never enters real regional supply calculations
                farm.setCropPlanConfirmed(false);
                farm.setPreviousCrops(String.join(", ", historyPool.subList(2, Math.min(5, historyPool.size()))));
                farm.setCropRotationHistory("[DEMO] " + historyPool.get(2) + " -> " + historyPool.get(Math.min(3, historyPool.size() - 1)) + " -> " + crop1Key);
                farm.setPreferredCrops(crop1Key + ", " + crop2Key + ", " + historyPool.get(2));
                farm.setFarmingExperienceYears(expYears);
                farm.setFarmingMethod(method);
                farm.setSowingSeason(today.getMonthValue() >= 10 || today.getMonthValue() <= 2 ? "Rabi" : "Kharif");
                farm.setExpectedSowingDate(today.minusDays(20L + (idx % 25)));
                farm.setFertilizerAvailability(idx % 4 == 0 ? "Moderate" : "Available");
                farm.setOrganicManureAvailable(idx % 3 != 0);
                farm.setMachineryAccess(idx % 2 == 0 ? "Tractor, Sprayer" : "Rotavator, Sprayer");
                farm.setTractorAvailable(idx % 2 == 0);
                farm.setDripAvailable("Drip".equalsIgnoreCase(irrMethod));
                farm.setStorageAvailable(idx % 3 == 0);
                farm.setFarmingConstraints("[DEMO PROFILE] Synthetic farmer record for KisanSetu demonstration & testing.");
                farm.setIsDemo(true);
                farm = farmRepository.save(farm);
                repairedFarms++;
            }

            // Ensure EXACTLY 2 current crop records in farmer_current_crops
            List<FarmerCurrentCrop> existingCur = currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId());
            if (existingCur.isEmpty()) {
                double cultArea = farm.getCultivatedArea() != null ? farm.getCultivatedArea() : 3.0;
                double area1 = round2(Math.max(0.25, cultArea * 0.55));
                double area2 = round2(Math.max(0.25, Math.min(cultArea - area1, cultArea * 0.45)));
                if (area1 + area2 > cultArea) {
                    area2 = round2(Math.max(0.1, cultArea - area1));
                }

                FarmerCurrentCrop c1 = buildDemoCurrentCrop(farmer, farm, SUPPORTED_CROPS.get(crop1Key), area1,
                        growthStages.get(idx % growthStages.size()), idx, 0, today, village, taluka, district);
                FarmerCurrentCrop c2 = buildDemoCurrentCrop(farmer, farm, SUPPORTED_CROPS.get(crop2Key), area2,
                        growthStages.get((idx + 2) % growthStages.size()), idx, 1, today, village, taluka, district);

                currentCropRepository.save(c1);
                currentCropRepository.save(c2);
                addedCurrent += 2;
            }

            // Ensure 3 or 4 previous crop records in farmer_previous_crops (alternating 4 and 3 -> avg 3.5 -> 525 total)
            List<FarmerPreviousCrop> existingPrev = previousCropRepository.findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(farmer.getId());
            if (existingPrev.isEmpty()) {
                int historyCount = (seq % 2 == 0) ? 4 : 3;
                List<String> historyNames = new ArrayList<>();
                List<FarmerPreviousCrop> toSavePrev = new ArrayList<>();

                // Distinct seasonal rotation offsets over 2024-2026
                int[] years = new int[]{2026, 2025, 2025, 2024};
                String[] seasonSlots = new String[]{"Kharif", "Rabi", "Kharif", "Rabi"};

                for (int h = 0; h < historyCount; h++) {
                    String prevCropKey = historyPool.get((h + 2) % historyPool.size());
                    CropVarietySpec spec = SUPPORTED_CROPS.get(prevCropKey);
                    int yr = years[h];
                    String seas = resolveHistorySeason(spec, seasonSlots[h]);
                    FarmerPreviousCrop prev = buildDemoPreviousCrop(farmer, farm, spec, yr, seas, idx, h);
                    toSavePrev.add(prev);
                    historyNames.add(spec.cropName);
                }
                previousCropRepository.saveAll(toSavePrev);
                addedPrevious += toSavePrev.size();

                if (farm.getPreviousCrops() == null || farm.getPreviousCrops().trim().isEmpty()) {
                    farm.setPreviousCrops(String.join(", ", historyNames));
                    farmRepository.save(farm);
                }
            }
        }

        return new int[]{createdUsers, repairedFarms, addedCurrent, addedPrevious};
    }

    private FarmerCurrentCrop buildDemoCurrentCrop(
            Farmer farmer,
            Farm farm,
            CropVarietySpec spec,
            double area,
            String stage,
            int farmerIdx,
            int slot,
            LocalDate today,
            String village,
            String taluka,
            String district) {

        FarmerCurrentCrop cc = new FarmerCurrentCrop();
        cc.setFarmer(farmer);
        cc.setCropName(spec.cropName);
        cc.setVariety(spec.varieties.get((farmerIdx + slot) % spec.varieties.size()));
        cc.setCultivatedArea(area);
        cc.setAreaUnit(farm.getLandUnit() != null ? farm.getLandUnit() : "ACRE");
        cc.setDistrict(district);
        cc.setFarmLocation(village + ", Tal. " + taluka + ", " + district);

        int daysElapsed;
        switch (stage) {
            case "SOWN": daysElapsed = 8 + (farmerIdx % 8); break;
            case "GROWING": daysElapsed = 28 + (farmerIdx % 16); break;
            case "FLOWERING": daysElapsed = Math.min(spec.durationDays - 30, 50 + (farmerIdx % 14)); break;
            case "FRUITING": daysElapsed = Math.min(spec.durationDays - 18, 68 + (farmerIdx % 12)); break;
            default: daysElapsed = Math.max(15, spec.durationDays - 12); break;
        }
        LocalDate sowDate = today.minusDays(daysElapsed);
        LocalDate harvDate = sowDate.plusDays(spec.durationDays);
        if (!harvDate.isAfter(today)) {
            harvDate = today.plusDays(12 + (slot * 14));
        }

        cc.setSowingDate(sowDate);
        cc.setExpectedHarvestDate(harvDate);
        cc.setSeason(spec.seasons.get((farmerIdx + slot) % spec.seasons.size()));
        cc.setIrrigationMethod(farm.getIrrigationType() != null ? farm.getIrrigationType() : "Drip");
        cc.setGrowthStage(stage);
        cc.setCropStatus(stage);
        double areaAcres = farm.toAcres(area);
        double midYieldPerAcre = (spec.yieldPerAcreMin + spec.yieldPerAcreMax) / 2.0;
        cc.setExpectedYield(round2(Math.max(1.0, areaAcres * midYieldPerAcre)));
        cc.setYieldUnit("Quintal");
        cc.setNotes("[DEMO/TEST DATA] Simulated active cultivation record (" + spec.cropName + ").");
        cc.setArchivedToPrevious(false);
        cc.setIsDemo(true);
        return cc;
    }

    private FarmerPreviousCrop buildDemoPreviousCrop(
            Farmer farmer,
            Farm farm,
            CropVarietySpec spec,
            int year,
            String season,
            int farmerIdx,
            int slot) {

        FarmerPreviousCrop prev = new FarmerPreviousCrop();
        prev.setFarmer(farmer);
        prev.setCropName(spec.cropName);
        prev.setVariety(spec.varieties.get((farmerIdx + slot + 1) % spec.varieties.size()));

        double farmCult = farm.getCultivatedArea() != null ? farm.getCultivatedArea() : 3.0;
        double ratio = (slot % 2 == 0) ? 0.60 : 0.45;
        double area = round2(Math.max(0.4, farmCult * ratio));
        String unit = farm.getLandUnit() != null ? farm.getLandUnit() : "ACRE";
        prev.setCultivatedArea(area);
        prev.setAreaUnit(unit);
        prev.setSeason(season);
        prev.setCropYear(year);

        LocalDate sowDate;
        if ("Kharif".equalsIgnoreCase(season)) {
            sowDate = LocalDate.of(year, 6, 15 + ((farmerIdx + slot) % 14));
        } else if ("Summer".equalsIgnoreCase(season)) {
            sowDate = LocalDate.of(year, 2, 10 + ((farmerIdx + slot) % 15));
        } else {
            // Rabi season harvested in requested year (e.g., sown Nov/Dec prior year or Jan of cropYear)
            int sowYr = Math.max(2023, year - 1);
            sowDate = LocalDate.of(sowYr, 11, 5 + ((farmerIdx + slot) % 20));
        }
        LocalDate harvDate = sowDate.plusDays(spec.durationDays);
        LocalDate safeMaxHarv = LocalDate.now().minusDays(20L + slot * 10L);
        if (harvDate.isAfter(safeMaxHarv)) {
            harvDate = safeMaxHarv.minusDays(5);
            sowDate = harvDate.minusDays(spec.durationDays);
        }

        prev.setSowingDate(sowDate);
        prev.setHarvestDate(harvDate);
        prev.setCropYear(harvDate.getYear());
        prev.setSowingPeriod(sowDate.format(MONTH_YR_FMT));
        prev.setHarvestPeriod(harvDate.format(MONTH_YR_FMT));

        double areaAcres = farm.toAcres(area);
        double factor = 0.85 + (((farmerIdx + slot) % 7) * 0.04);
        double yPerAcre = (spec.yieldPerAcreMin + (spec.yieldPerAcreMax - spec.yieldPerAcreMin) * 0.5) * factor;
        prev.setActualYield(round2(Math.max(1.0, areaAcres * yPerAcre)));
        prev.setYieldUnit("Quintal");
        // Keep sellingPrice/totalRevenue null so synthetic demo values are never confused with official AGMARKNET prices
        prev.setSellingPrice(null);
        prev.setTotalRevenue(null);
        prev.setMandiSold(null);
        prev.setIsDemo(true);
        prev.setNotes("[DEMO/TEST DATA] Synthetic sample yield (" + prev.getActualYield() + " qtl) for demo rotation history.");
        return prev;
    }

    private List<String> build15CropRotationPool(String crop1Key, String crop2Key, int idx) {
        List<String> out = new ArrayList<>();
        out.add(crop1Key);
        out.add(crop2Key);
        int start = (idx * 3) % MASTER_15_CROPS.size();
        for (int k = 0; k < MASTER_15_CROPS.size(); k++) {
            String candidate = MASTER_15_CROPS.get((start + k) % MASTER_15_CROPS.size());
            if (!out.contains(candidate) && SUPPORTED_CROPS.containsKey(candidate)) {
                out.add(candidate);
            }
        }
        return out;
    }

    private List<String> validateUniqueNames(Set<String> genuineExistingNames) {
        if (VERIFIED_150_MAHARASHTRIAN_NAMES.size() != TARGET_DEMO_FARMERS) {
            throw new IllegalStateException("Expected " + TARGET_DEMO_FARMERS + " demo farmer names, found " + VERIFIED_150_MAHARASHTRIAN_NAMES.size());
        }
        Set<String> seen = new HashSet<>();
        List<String> cleanList = new ArrayList<>(TARGET_DEMO_FARMERS);
        for (String raw : VERIFIED_150_MAHARASHTRIAN_NAMES) {
            String clean = raw.trim().replaceAll("\\s+", " ");
            String norm = clean.toLowerCase(Locale.ROOT);
            if (!seen.add(norm)) {
                throw new IllegalStateException("Duplicate demo farmer name detected: " + clean);
            }
            if (genuineExistingNames != null && genuineExistingNames.contains(norm)) {
                throw new IllegalStateException("Demo farmer name collides with existing genuine farmer: " + clean);
            }
            if (norm.contains("ramesh")) {
                throw new IllegalStateException("Demo farmer name must not collide with baseline 'Ramesh' search assertions: " + clean);
            }
            cleanList.add(clean);
        }
        return cleanList;
    }

    private List<MaharashtraGeoCatalog.DistrictInfo> buildDistrictPool() {
        List<MaharashtraGeoCatalog.DistrictInfo> out = new ArrayList<>();
        for (MaharashtraGeoCatalog.DistrictInfo info : MaharashtraGeoCatalog.getAllDistricts()) {
            // Prioritize all agricultural & peri-urban Maharashtra districts (skip non-agricultural Mumbai City core)
            if ("Mumbai City".equalsIgnoreCase(info.canonicalName)) {
                continue;
            }
            out.add(info);
        }
        return out;
    }

    private String resolveVerifiedLocation(String district, String taluka) {
        String key = (district + "|" + taluka).toLowerCase(Locale.ROOT);
        String mapped = VERIFIED_TALUKA_TOWNS.get(key);
        return mapped != null ? mapped : taluka;
    }

    private String allocateUniqueDemoMobile(int seq) {
        long candidate = 9000001000L + seq;
        while (userRepository.existsByMobile(String.valueOf(candidate))) {
            candidate += 1000L;
        }
        return String.valueOf(candidate);
    }

    private List<String> selectRegionallySuitableCrops(String district, List<String> fallbackPool, int idx) {
        String d = district != null ? district.toLowerCase(Locale.ROOT) : "";
        List<String> regional;
        if (d.contains("nashik") || d.contains("ahmednagar") || d.contains("pune") || d.contains("dhule")) {
            regional = Arrays.asList("Onion", "Tomato", "Wheat", "Soybean", "Potato", "Gram", "Sugarcane", "Cauliflower", "Cabbage", "Bajra");
        } else if (d.contains("solapur") || d.contains("beed") || d.contains("osmanabad") || d.contains("latur") || d.contains("jalna") || d.contains("aurangabad") || d.contains("parbhani") || d.contains("hingoli") || d.contains("nanded")) {
            regional = Arrays.asList("Soybean", "Tur / Arhar", "Gram", "Jowar", "Cotton", "Onion", "Bajra", "Wheat", "Maize", "Chili");
        } else if (d.contains("kolhapur") || d.contains("sangli") || d.contains("satara")) {
            regional = Arrays.asList("Sugarcane", "Groundnut", "Soybean", "Jowar", "Potato", "Tomato", "Maize", "Chili", "Brinjal", "Wheat");
        } else if (d.contains("amravati") || d.contains("akola") || d.contains("buldhana") || d.contains("washim") || d.contains("yavatmal") || d.contains("wardha") || d.contains("nagpur") || d.contains("jalgaon") || d.contains("nandurbar")) {
            regional = Arrays.asList("Cotton", "Soybean", "Tur / Arhar", "Gram", "Wheat", "Chili", "Maize", "Jowar", "Groundnut", "Brinjal");
        } else if (d.contains("bhandara") || d.contains("gondia") || d.contains("chandrapur") || d.contains("gadchiroli")) {
            regional = Arrays.asList("Rice", "Soybean", "Gram", "Tur / Arhar", "Wheat", "Chili", "Brinjal", "Tomato", "Maize");
        } else if (d.contains("raigad") || d.contains("ratnagiri") || d.contains("sindhudurg") || d.contains("thane") || d.contains("palghar") || d.contains("mumbai")) {
            regional = Arrays.asList("Rice", "Groundnut", "Brinjal", "Chili", "Tomato", "Cabbage", "Cauliflower", "Maize");
        } else {
            regional = fallbackPool;
        }

        // Rotate start offset so every farmer in the same district gets varied combinations across all 18 supported crops
        List<String> combined = new ArrayList<>();
        int start = idx % regional.size();
        for (int k = 0; k < regional.size(); k++) {
            String item = regional.get((start + k) % regional.size());
            if (!combined.contains(item) && SUPPORTED_CROPS.containsKey(item)) {
                combined.add(item);
            }
        }
        int fbStart = (idx * 3) % fallbackPool.size();
        for (int k = 0; k < fallbackPool.size() && combined.size() < 6; k++) {
            String item = fallbackPool.get((fbStart + k) % fallbackPool.size());
            if (!combined.contains(item)) {
                combined.add(item);
            }
        }
        return combined;
    }

    private String pickRegionalSoil(String district, List<String> soils, int idx) {
        String d = district != null ? district.toLowerCase(Locale.ROOT) : "";
        if (d.contains("raigad") || d.contains("ratnagiri") || d.contains("sindhudurg") || d.contains("gadchiroli")) {
            return idx % 3 == 0 ? "Alluvial" : "Red";
        }
        if (d.contains("gondia") || d.contains("bhandara") || d.contains("thane") || d.contains("palghar")) {
            return idx % 2 == 0 ? "Clay" : "Alluvial";
        }
        if (d.contains("solapur") || d.contains("beed")) {
            return idx % 4 == 0 ? "Sandy" : "Black";
        }
        if (idx % 5 == 0) return soils.get(idx % soils.size());
        return idx % 3 == 0 ? "Alluvial" : "Black";
    }

    private String pickRegionalIrrigation(String district, List<String> methods, int idx) {
        String d = district != null ? district.toLowerCase(Locale.ROOT) : "";
        if (d.contains("nashik") || d.contains("pune") || d.contains("ahmednagar") || d.contains("kolhapur") || d.contains("sangli")) {
            return Arrays.asList("Drip", "Sprinkler", "Canal", "Borewell").get(idx % 4);
        }
        if (d.contains("ratnagiri") || d.contains("sindhudurg") || d.contains("raigad") || d.contains("gadchiroli")) {
            return Arrays.asList("Rain-fed", "Canal", "Borewell").get(idx % 3);
        }
        return methods.get(idx % methods.size());
    }

    private String resolveHistorySeason(CropVarietySpec spec, String preferred) {
        if (spec.seasons.contains(preferred)) return preferred;
        return spec.seasons.get(0);
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
