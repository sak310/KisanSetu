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
    const confirmText = typeof window.getTranslation === "function"
        ? window.getTranslation("logoutConfirm", "Are you sure you want to log out of KisanSetu?")
        : "Are you sure you want to log out of KisanSetu?";
    if (confirm(confirmText)) {
        if (window.KisanSetuAPI && window.KisanSetuAPI.auth) {
            window.KisanSetuAPI.auth.logout().catch(console.warn);
        } else {
            localStorage.removeItem("kisanSetuToken");
            localStorage.removeItem("kisanSetuUser");
            localStorage.removeItem("farmerLoggedIn");
            localStorage.removeItem("farmerUserId");
            localStorage.removeItem("farmerUsername");
            localStorage.removeItem("farmerName");
            localStorage.removeItem("farmerMobile");
            localStorage.removeItem("farmerAge");
            localStorage.removeItem("farmerAadhaar");
            localStorage.removeItem("farmerDistrict");
            localStorage.removeItem("farmerTaluka");
            localStorage.removeItem("farmerVillage");
            localStorage.removeItem("farmerProfilePhoto");
        }
        window.location.href = "../farmer-login.html";
    }
};

// Profile Photo Helpers (No hardcoded personal fallback)
window.isLegacyProfilePhoto = function(url) {
    if (!url || typeof url !== "string") return true;
    const normalized = url.trim().toLowerCase();
    return !normalized ||
        normalized.includes("farmer-profile.jpg") ||
        normalized.endsWith("/farmer.jpg") ||
        normalized === "assets/images/farmer.jpg" ||
        normalized === "../assets/images/farmer.jpg";
};

window.getNeutralAvatarSvg = function(name) {
    const cleanName = (name || "").trim();
    let initials = "";
    if (cleanName && cleanName.toLowerCase() !== "farmer") {
        const parts = cleanName.split(/\s+/).filter(Boolean);
        initials = parts.length >= 2
            ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
            : cleanName.slice(0, 2).toUpperCase();
    }
    let inner;
    if (initials) {
        const safeInitials = initials.replace(/[<>&"']/g, "");
        inner = `<text x="50%" y="54%" dominant-baseline="middle" text-anchor="middle" fill="#ffffff" font-family="Inter, Arial, sans-serif" font-size="26" font-weight="700">${safeInitials}</text>`;
    } else {
        inner = `<circle cx="32" cy="24" r="10" fill="#ffffff"/><path d="M14 52c0-9.94 8.06-18 18-18s18 8.06 18 18" fill="#ffffff"/>`;
    }
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="#16a34a"/>${inner}</svg>`;
    return "data:image/svg+xml;charset=UTF-8," + encodeURIComponent(svg);
};

window.applyFarmerProfilePhoto = function(photoUrl, farmerName) {
    const name = farmerName || localStorage.getItem("farmerName") || "Farmer";
    const resolvedSrc = !window.isLegacyProfilePhoto(photoUrl)
        ? photoUrl
        : window.getNeutralAvatarSvg(name);

    const photoSelectors = [
        "#profilePhoto",
        "#sidebarPhoto",
        ".sidebar-photo",
        ".topbar-photo",
        ".profile-photo",
        ".profile-image",
        ".top-profile",
        ".sidebar-profile img",
        ".profile-mini img"
    ];
    photoSelectors.forEach(function(selector) {
        document.querySelectorAll(selector).forEach(function(img) {
            img.src = resolvedSrc;
        });
    });
};

// 3. Document Ready: Attach UI behaviors
document.addEventListener("DOMContentLoaded", function() {
    // Load farmer name into all matching elements
    const farmerName = localStorage.getItem("farmerName") || "Farmer";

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

    // Determine authenticated user's profile photo (never fall back to personal image)
    const activeUsername = localStorage.getItem("farmerUsername") || "";
    const sessionPhoto = localStorage.getItem("farmerProfilePhoto") ||
        (activeUsername ? localStorage.getItem("kisanSetuPhoto_" + activeUsername) : null);

    if (window.isLegacyProfilePhoto(sessionPhoto)) {
        localStorage.removeItem("farmerProfilePhoto");
    }
    window.applyFarmerProfilePhoto(sessionPhoto, farmerName);

    // Sync authoritative farmer profile & photo from backend when authenticated
    const token = localStorage.getItem("kisanSetuToken");
    if (window.KisanSetuAPI && window.KisanSetuAPI.farmer && token && token !== "demo-token-offline") {
        window.KisanSetuAPI.farmer.getProfile().then(function(profile) {
            if (!profile) return;
            const syncedName = profile.fullName || farmerName;
            nameElements.forEach(function(id) {
                const el = document.getElementById(id);
                if (el) el.textContent = syncedName;
            });
            window.applyFarmerProfilePhoto(profile.profilePhotoUrl, syncedName);
        }).catch(function() { /* Offline or unauthenticated fallback already applied */ });
    }

    // Attach fallback to any broken profile images
    document.querySelectorAll("img").forEach(function(img) {
        img.addEventListener("error", function() {
            if (!this.dataset.hasFallback) {
                this.dataset.hasFallback = "true";
                if (this.classList.contains("sidebar-photo") || this.classList.contains("topbar-photo") || this.classList.contains("profile-photo") || this.classList.contains("top-profile") || this.classList.contains("profile-image") || this.id === "profilePhoto" || this.id === "sidebarPhoto") {
                    this.src = window.getNeutralAvatarSvg(localStorage.getItem("farmerName") || "Farmer");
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

// =========================================================
// SHARED FARM IMPACT & PARAMETERS RENDERING HELPERS
// =========================================================
window.ksTranslate = function(key, params, fallback) {
    if (typeof window.getTranslation === "function") {
        const val = window.getTranslation(key, params);
        if (val && val !== key) return val;
    }
    return fallback !== undefined ? fallback : key;
};

window.ksCropImagePath = function(imageFileOrCrop) {
    const val = (imageFileOrCrop || "").trim();
    if (!val) return "../assets/images/onion.png";
    if (/\.(png|jpg|jpeg|webp)$/i.test(val)) {
        return "../assets/images/" + val;
    }
    const map = {
        onion: "onion.png",
        tomato: "tomato.png",
        wheat: "wheat.png",
        soybean: "soybean.png",
        chili: "chili.png",
        chilli: "chili.png",
        turmeric: "turmeric.png",
        cotton: "Cotton.png"
    };
    return "../assets/images/" + (map[val.toLowerCase()] || "seeds.png");
};

window.ksFormatRupee = function(val) {
    if (val === null || val === undefined || isNaN(val)) return "--";
    return "₹" + Math.round(Number(val)).toLocaleString("en-IN");
};

window.renderFarmProfileImpactSection = function(containerOrId, bundle) {
    const container = typeof containerOrId === "string"
        ? document.getElementById(containerOrId)
        : containerOrId;
    if (!container || !bundle) return;

    const t = window.ksTranslate;
    const impacts = Array.isArray(bundle.farmProfileImpacts) ? bundle.farmProfileImpacts : [];
    const params = bundle.parametersUsed || {};
    const calcTime = bundle.calculatedAt ? new Date(bundle.calculatedAt).toLocaleString() : new Date().toLocaleString();

    const cropLocal = function(name) {
        const key = (name || "Onion").toLowerCase().replace("chilli", "chili");
        return t(key, null, name || "Onion");
    };

    const cardsHtml = impacts.map(function(imp) {
        const st = (imp.statusCode || "INFO").toLowerCase();
        const cls = st === "positive" ? "impact-positive" : (st === "limiting" ? "impact-limiting" : (st === "caution" ? "impact-caution" : "impact-info"));
        const p = Object.assign({}, imp.params || {});
        if (p.crop) p.crop = cropLocal(p.crop);
        if (p.harvestMonth) p.harvestMonthName = t("month" + p.harvestMonth, null, "Month " + p.harvestMonth);
        const text = t(imp.messageCode, p, (imp.parameterKey || "") + ": " + JSON.stringify(p));
        return `<div class="farm-impact-item ${cls}">${text}</div>`;
    }).join("");

    const np = t("notProvidedShort", null, "Not provided");
    const soilLabel = params.soilType === "Unknown" ? t("dontKnowOption", null, "Don't Know") : (params.soilType || np);
    const fertLabel = params.soilFertility === "Unknown" ? t("dontKnowOption", null, "Don't Know") : (params.soilFertility || np);
    const paramPills = [
        [t("district", null, "District"), params.district || np],
        [t("taluka", null, "Taluka"), params.taluka || np],
        [t("soilType", null, "Soil Type"), soilLabel],
        [t("soilFertilityLabel", null, "Fertility"), fertLabel],
        [t("irrigationType", null, "Irrigation"), params.irrigationType || np],
        [t("waterAvailability", null, "Water"), params.waterAvailability || np],
        [t("cultivatedArea", null, "Cultivable Area"), (params.cultivatedAreaAcres != null ? params.cultivatedAreaAcres : "--") + " " + t("acresUnit", null, "Acres")],
        [t("sowingSeasonLabel", null, "Season"), params.sowingSeason || np],
        [t("sowingDate", null, "Sowing Date"), params.expectedSowingDate || np],
        [t("farmingMethodLabel", null, "Method"), params.farmingMethod || np],
        [t("currentCrop", null, "Active Crop"), params.activeCrop || np],
        [t("previousCrops", null, "Previous Crops"), params.previousCrops || np],
        [t("preferredCropsLabel", null, "Preferred Crops"), params.preferredCrops || np]
    ].map(function(pair) {
        return `<span class="farm-param-pill"><strong>${pair[0]}:</strong> ${pair[1]}</span>`;
    }).join("");

    const baseId = typeof containerOrId === "string" ? containerOrId : (container.id || "ksFarmImpact");
    const panelId = baseId + "_paramsPanel";
    const changedBanner = (bundle.changedParameters && bundle.changedParameters.length > 0)
        ? `<div class="ks-change-banner"><i class="bi bi-arrow-repeat"></i> ${t("recalcChangedPrefix", null, "Recalculated after updating")}: ${bundle.changedParameters.join(", ")}</div>`
        : "";

    container.innerHTML = `
        <div class="farm-impact-card">
            <div class="farm-impact-header">
                <div class="farm-impact-title">
                    <i class="bi bi-sliders2-vertical"></i>
                    <span>${t("farmProfileImpactTitle", null, "Farm Profile Impact")}</span>
                </div>
                <div class="farm-impact-actions">
                    <span class="ks-calc-stamp">${t("lastCalculatedLabel", null, "Calculated")}: ${calcTime}</span>
                    <button type="button" class="ks-params-btn" onclick="document.getElementById('${panelId}').classList.toggle('show')">
                        <i class="bi bi-eye"></i> ${t("viewParamsUsedBtn", null, "View Parameters Used")}
                    </button>
                </div>
            </div>
            <div class="farm-impact-grid">${cardsHtml}</div>
            ${changedBanner}
            <div class="farm-params-panel" id="${panelId}">
                <div style="font-size:12px;font-weight:700;margin-bottom:8px;color:#173b2b;">${t("paramsUsedHeading", null, "Saved Farm Parameters Applied in Calculations")}:</div>
                <div class="farm-params-pills">${paramPills}</div>
            </div>
        </div>
    `;
};
