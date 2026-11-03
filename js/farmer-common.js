// =========================================================
// KISANSETU FARMER PORTAL — COMMON CONTROLLER
// Session protection, profile sync, sidebar toggle & logout
// =========================================================

// 1. Session verification
(function verifyFarmerSession() {
    const isLoggedIn = localStorage.getItem("farmerLoggedIn");
    if (isLoggedIn !== "true") {
        console.warn("No active session found. Initializing demo session for Ramesh Patil.");
        localStorage.setItem("farmerLoggedIn", "true");
        localStorage.setItem("farmerName", "Ramesh Patil");
        localStorage.setItem("farmerUsername", "farmer");
    }
})();

// 2. Global Farmer Logout Handler
window.logoutFarmer = function() {
    if (confirm("Are you sure you want to log out of KisanSetu?")) {
        localStorage.removeItem("farmerLoggedIn");
        localStorage.removeItem("farmerUsername");
        localStorage.removeItem("farmerName");
        localStorage.removeItem("farmerMobile");
        localStorage.removeItem("farmerAge");
        localStorage.removeItem("farmerAadhaar");
        localStorage.removeItem("farmerDistrict");
        localStorage.removeItem("farmerTaluka");

        window.location.href = "../farmer-login.html";
    }
};

// 3. Document Ready: Attach UI behaviors
document.addEventListener("DOMContentLoaded", function() {
    // Load farmer name into all matching elements
    const farmerName = localStorage.getItem("farmerName") || "Ramesh Patil";

    const nameElements = [
        "farmerNameDisplay",
        "profileName",
        "sidebarName",
        "topbarFarmerName",
        "farmerName"
    ];

    nameElements.forEach(function(id) {
        const el = document.getElementById(id);
        if (el) {
            el.textContent = farmerName;
        }
    });

    // Check if custom uploaded profile photo exists
    const savedPhoto = localStorage.getItem("farmerProfilePhoto");
    if (savedPhoto) {
        const photoSelectors = [
            "#profilePhoto",
            "#sidebarPhoto",
            ".sidebar-photo",
            ".profile-image",
            ".top-profile",
            ".sidebar-profile img",
            ".profile-mini img"
        ];
        photoSelectors.forEach(function(selector) {
            document.querySelectorAll(selector).forEach(function(img) {
                img.src = savedPhoto;
            });
        });
    }

    // Attach fallback to any broken images
    document.querySelectorAll("img").forEach(function(img) {
        img.addEventListener("error", function() {
            if (!this.dataset.hasFallback) {
                this.dataset.hasFallback = "true";
                if (this.classList.contains("sidebar-photo") || this.classList.contains("profile-photo") || this.classList.contains("top-profile") || this.classList.contains("profile-image") || this.id === "profilePhoto" || this.id === "sidebarPhoto") {
                    this.src = "https://ui-avatars.com/api/?name=" + encodeURIComponent(farmerName) + "&background=16a34a&color=fff";
                }
            }
        });
    });

    // Mobile sidebar toggle (supports both #menuBtn, #mobileMenu, and .mobile-menu)
    const toggleButtons = [
        document.getElementById("menuBtn"),
        document.getElementById("mobileMenu"),
        document.querySelector(".mobile-menu")
    ].filter(Boolean);

    const sidebar = document.getElementById("sidebar");

    // Create sidebar overlay element if missing
    let overlay = document.querySelector(".sidebar-overlay");
    if (!overlay && sidebar) {
        overlay = document.createElement("div");
        overlay.className = "sidebar-overlay";
        document.body.appendChild(overlay);
    }

    function toggleNav(e) {
        if (e) e.stopPropagation();
        if (sidebar) {
            sidebar.classList.toggle("open");
            sidebar.classList.toggle("show");
        }
        if (overlay) {
            overlay.classList.toggle("active");
        }
    }

    toggleButtons.forEach(function(btn) {
        btn.addEventListener("click", toggleNav);
    });

    if (overlay && sidebar) {
        overlay.addEventListener("click", function() {
            sidebar.classList.remove("open");
            sidebar.classList.remove("show");
            overlay.classList.remove("active");
        });
    }

    // Global Notification Dropdown Toggle
    window.toggleNotifications = function(e) {
        if (e) e.stopPropagation();
        const dropdown = document.getElementById("notificationDropdown");
        if (dropdown) {
            dropdown.classList.toggle("show");
        }
    };

    // Close notification dropdown when clicking outside
    document.addEventListener("click", function(e) {
        const dropdown = document.getElementById("notificationDropdown");
        const btn = document.getElementById("notificationBtn");
        if (dropdown && dropdown.classList.contains("show")) {
            if (btn && !btn.contains(e.target) && !dropdown.contains(e.target)) {
                dropdown.classList.remove("show");
            }
        }
    });
});
