// ==========================================
// KISANSETU LOGIN JAVASCRIPT
// ==========================================


// ==========================================
// PASSWORD SHOW / HIDE
// ==========================================

function togglePassword(inputId, button) {

    const passwordInput = document.getElementById(inputId);
    const icon = button.querySelector("i");

    if (!passwordInput) {
        console.error("Password input not found:", inputId);
        return;
    }

    if (passwordInput.type === "password") {

        passwordInput.type = "text";

        icon.classList.remove("bi-eye");
        icon.classList.add("bi-eye-slash");

    } else {

        passwordInput.type = "password";

        icon.classList.remove("bi-eye-slash");
        icon.classList.add("bi-eye");

    }
}


// ==========================================
// FARMER LOGIN
// ==========================================

document.addEventListener("DOMContentLoaded", function() {

    const farmerLoginForm =
        document.getElementById("farmerLoginForm");


    // Check form
    if (!farmerLoginForm) {

        console.error("❌ Farmer login form not found!");

        return;
    }


    console.log("✅ Farmer login JS loaded successfully");


    // ======================================
    // FORM SUBMIT
    // ======================================

    farmerLoginForm.addEventListener("submit", function(event) {

        // VERY IMPORTANT
        // Prevent normal GET form submission
        event.preventDefault();


        // ==================================
        // GET FORM VALUES
        // ==================================

        const fullName =
            farmerLoginForm
            .querySelector('[name="full_name"]')
            .value
            .trim();


        const mobile =
            farmerLoginForm
            .querySelector('[name="mobile"]')
            .value
            .trim();


        const age =
            farmerLoginForm
            .querySelector('[name="age"]')
            .value
            .trim();


        const aadhaar =
            farmerLoginForm
            .querySelector('[name="aadhaar"]')
            .value
            .trim();


        const district =
            farmerLoginForm
            .querySelector('[name="district"]')
            .value;


        const taluka =
            farmerLoginForm
            .querySelector('[name="taluka"]')
            .value
            .trim();


        const password =
            document
            .getElementById("farmerPassword")
            .value
            .trim();


        // ==================================
        // EMPTY FIELD VALIDATION
        // ==================================

        if (
            fullName === "" ||
            mobile === "" ||
            age === "" ||
            aadhaar === "" ||
            district === "" ||
            taluka === "" ||
            password === ""
        ) {

            alert("Please fill all the fields.");

            return;
        }


        // ==================================
        // MOBILE VALIDATION
        // ==================================

        if (!/^[0-9]{10}$/.test(mobile)) {

            alert("Please enter a valid 10-digit mobile number.");

            return;
        }


        // ==================================
        // AADHAAR VALIDATION
        // ==================================

        if (!/^[0-9]{12}$/.test(aadhaar)) {

            alert("Please enter a valid 12-digit Aadhaar number.");

            return;
        }


        // ==================================
        // AGE VALIDATION
        // ==================================

        const ageNumber = Number(age);

        if (ageNumber < 18 || ageNumber > 100) {

            alert("Age must be between 18 and 100.");

            return;
        }


        // ==================================
        // SAVE LOGIN STATUS
        // ==================================

        localStorage.setItem(
            "farmerLoggedIn",
            "true"
        );

        localStorage.setItem(
            "farmerName",
            fullName
        );

        localStorage.setItem(
            "farmerMobile",
            mobile
        );

        localStorage.setItem(
            "farmerAge",
            age
        );

        localStorage.setItem(
            "farmerDistrict",
            district
        );

        localStorage.setItem(
            "farmerTaluka",
            taluka
        );


        // ==================================
        // SUCCESS
        // ==================================

        alert(
            "Login successful! Welcome " + fullName
        );


        // ==================================
        // GO TO DASHBOARD
        // ==================================

        window.location.href =
            "farmer/dashboard.html";

    });

});