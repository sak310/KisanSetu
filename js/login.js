// =========================================================
// KISANSETU LOGIN & AUTHENTICATION JAVASCRIPT
// Handles Farmer, Vendor, and Government login validation
// NOTE: Frontend validation layer. Full Spring Security + JWT
// will be connected during the Backend Phase.
// =========================================================

// =========================================================
// PASSWORD SHOW / HIDE TOGGLE
// =========================================================
function togglePassword(inputId, button) {
    const passwordInput = document.getElementById(inputId);
    const icon = button ? button.querySelector("i") : null;

    if (!passwordInput) {
        console.error("Password input not found:", inputId);
        return;
    }

    if (passwordInput.type === "password") {
        passwordInput.type = "text";
        if (icon) {
            icon.classList.remove("bi-eye");
            icon.classList.add("bi-eye-slash");
        }
    } else {
        passwordInput.type = "password";
        if (icon) {
            icon.classList.remove("bi-eye-slash");
            icon.classList.add("bi-eye");
        }
    }
}

// =========================================================
// DEMO CREDENTIAL REPOSITORY & LOCAL REGISTRY
// =========================================================
const DEFAULT_DEMO_ACCOUNTS = {
    farmer: {
        username: "farmer",
        password: "farmer123",
        fullName: "Ramesh Patil",
        role: "farmer",
        district: "Pune",
        taluka: "Haveli"
    },
    vendor: {
        username: "vendor",
        password: "vendor123",
        fullName: "Suresh Mandi Traders",
        role: "vendor",
        district: "Nashik",
        taluka: "Nashik"
    },
    government: {
        username: "official",
        password: "govt123",
        fullName: "District Agri Officer",
        role: "government",
        district: "Pune",
        taluka: "Pune"
    }
};

function getRegisteredUsers() {
    try {
        const data = localStorage.getItem("kisanSetu_registered_users");
        return data ? JSON.parse(data) : {};
    } catch (e) {
        return {};
    }
}

// =========================================================
// FARMER LOGIN LOGIC
// =========================================================
document.addEventListener("DOMContentLoaded", function () {
    const farmerLoginForm = document.getElementById("farmerLoginForm");
    const loginMessage = document.getElementById("loginMessage");

    function showMessage(msg, isError) {
        if (!loginMessage) {
            alert(msg);
            return;
        }
        loginMessage.textContent = msg;
        loginMessage.style.display = "block";
        if (isError) {
            loginMessage.style.background = "#ffebe9";
            loginMessage.style.color = "#cf222e";
            loginMessage.style.border = "1px solid #ff8182";
        } else {
            loginMessage.style.background = "#dafbe1";
            loginMessage.style.color = "#116329";
            loginMessage.style.border = "1px solid #4ac26b";
        }
    }

    if (farmerLoginForm) {
        farmerLoginForm.addEventListener("submit", function (event) {
            event.preventDefault();

            const usernameInput = farmerLoginForm.querySelector('[name="username"]');
            const passwordInput = farmerLoginForm.querySelector('[name="password"]');

            const username = usernameInput ? usernameInput.value.trim() : "";
            const password = passwordInput ? passwordInput.value.trim() : "";

            // Empty field validation
            if (!username) {
                showMessage("Please enter your username.", true);
                if (usernameInput) usernameInput.focus();
                return;
            }

            if (!password) {
                showMessage("Please enter your password.", true);
                if (passwordInput) passwordInput.focus();
                return;
            }

            // Check against registered users and demo accounts
            const registered = getRegisteredUsers();
            let matchedUser = null;

            // Check registered user
            if (registered[username.toLowerCase()]) {
                const candidate = registered[username.toLowerCase()];
                if (candidate.password === password) {
                    matchedUser = candidate;
                }
            }

            // Check default demo account
            if (!matchedUser) {
                if (
                    (username.toLowerCase() === DEFAULT_DEMO_ACCOUNTS.farmer.username && password === DEFAULT_DEMO_ACCOUNTS.farmer.password) ||
                    (username.toLowerCase() === "kisan" && password === "kisan123") ||
                    (username.toLowerCase() === "admin" && password === "admin123")
                ) {
                    matchedUser = DEFAULT_DEMO_ACCOUNTS.farmer;
                }
            }

            if (!matchedUser) {
                showMessage("Invalid username or password. (Demo: farmer / farmer123, or click Create Account)", true);
                return;
            }

            // Successful authentication
            showMessage("Login successful! Redirecting to Dashboard...", false);

            // Set session token/flag (temporary frontend demo session)
            localStorage.setItem("farmerLoggedIn", "true");
            localStorage.setItem("farmerUsername", username);
            localStorage.setItem("farmerName", matchedUser.fullName || "Ramesh Patil");
            if (matchedUser.district) localStorage.setItem("farmerDistrict", matchedUser.district);
            if (matchedUser.taluka) localStorage.setItem("farmerTaluka", matchedUser.taluka);

            setTimeout(function () {
                window.location.href = "farmer/dashboard.html";
            }, 600);
        });
    }

    // =====================================================
    // VENDOR LOGIN LOGIC
    // =====================================================
    const vendorLoginForm = document.getElementById("vendorLoginForm");
    if (vendorLoginForm) {
        vendorLoginForm.addEventListener("submit", function (event) {
            event.preventDefault();

            const usernameInput = vendorLoginForm.querySelector('[name="vendor_id"]') || vendorLoginForm.querySelector('[name="username"]');
            const passwordInput = vendorLoginForm.querySelector('[name="password"]');

            const username = usernameInput ? usernameInput.value.trim() : "";
            const password = passwordInput ? passwordInput.value.trim() : "";

            if (!username || !password) {
                alert("Please enter both username/mobile and password.");
                return;
            }

            const registered = getRegisteredUsers();
            let isValid = false;

            if (registered[username.toLowerCase()] && registered[username.toLowerCase()].password === password && registered[username.toLowerCase()].role === "vendor") {
                isValid = true;
            } else if (username.toLowerCase() === "vendor" && password === "vendor123") {
                isValid = true;
            }

            if (!isValid) {
                alert("Invalid vendor credentials. (Demo: vendor / vendor123, or register as vendor)");
                return;
            }

            localStorage.setItem("vendorLoggedIn", "true");
            localStorage.setItem("vendorUsername", username);
            window.location.href = "vendor/dashboard.html";
        });
    }

    // =====================================================
    // GOVERNMENT LOGIN LOGIC
    // =====================================================
    const governmentLoginForm = document.getElementById("governmentLoginForm");
    if (governmentLoginForm) {
        governmentLoginForm.addEventListener("submit", function (event) {
            event.preventDefault();

            const officialInput = governmentLoginForm.querySelector('[name="official_id"]') || governmentLoginForm.querySelector('[name="username"]');
            const passwordInput = governmentLoginForm.querySelector('[name="password"]');

            const username = officialInput ? officialInput.value.trim() : "";
            const password = passwordInput ? passwordInput.value.trim() : "";

            if (!username || !password) {
                alert("Please enter your official ID / email and password.");
                return;
            }

            const registered = getRegisteredUsers();
            let isValid = false;

            if (registered[username.toLowerCase()] && registered[username.toLowerCase()].password === password && registered[username.toLowerCase()].role === "government") {
                isValid = true;
            } else if (username.toLowerCase() === "official" && password === "govt123") {
                isValid = true;
            }

            if (!isValid) {
                alert("Invalid official credentials. (Demo: official / govt123)");
                return;
            }

            alert("Government official authenticated! The Government administrative dashboard will be connected during the Backend Phase.");
        });
    }
});
