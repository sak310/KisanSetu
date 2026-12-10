/**
 * =========================================================
 * KisanSetu Unified API Client
 * Connects frontend modules to Spring Boot 2.7.x REST API
 * Handles JWT token storage, error states, and offline fallback
 * =========================================================
 */

(function(window) {
    "use strict";

    const API_BASE_URL = (window.KISANSETU_API_BASE_URL || "http://localhost:8080/api/v1").replace(/\/+$/, "");
    const TOKEN_KEY = "kisanSetuToken";
    const USER_KEY = "kisanSetuUser";

    // Helper to get JWT token
    function getToken() {
        return localStorage.getItem(TOKEN_KEY);
    }

    function isLegacyDefaultPhoto(url) {
        if (!url || typeof url !== "string") return true;
        const normalized = url.trim().toLowerCase();
        return !normalized || normalized.includes("farmer-profile.jpg") || normalized.endsWith("/farmer.jpg") || normalized === "assets/images/farmer.jpg" || normalized === "../assets/images/farmer.jpg";
    }

    // Helper to set JWT token and user info
    function setAuth(token, user) {
        if (token) localStorage.setItem(TOKEN_KEY, token);
        if (user) {
            localStorage.removeItem("farmerProfilePhoto");
            localStorage.removeItem("farmerAge");
            localStorage.removeItem("farmerAadhaar");

            localStorage.setItem(USER_KEY, JSON.stringify(user));
            if (user.userId !== undefined && user.userId !== null) localStorage.setItem("farmerUserId", String(user.userId));
            if (user.username) localStorage.setItem("farmerUsername", user.username);
            if (user.fullName) localStorage.setItem("farmerName", user.fullName);
            if (user.mobile) localStorage.setItem("farmerMobile", user.mobile);
            if (user.district) localStorage.setItem("farmerDistrict", user.district);
            if (user.taluka) localStorage.setItem("farmerTaluka", user.taluka);
            if (user.village) localStorage.setItem("farmerVillage", user.village);
            if (user.age !== undefined && user.age !== null) localStorage.setItem("farmerAge", String(user.age));

            const photoKey = user.username ? "kisanSetuPhoto_" + user.username : null;
            if (!isLegacyDefaultPhoto(user.profilePhotoUrl)) {
                localStorage.setItem("farmerProfilePhoto", user.profilePhotoUrl);
                if (photoKey) localStorage.setItem(photoKey, user.profilePhotoUrl);
            } else {
                localStorage.removeItem("farmerProfilePhoto");
                if (photoKey && token && token !== "demo-token-offline") {
                    localStorage.removeItem(photoKey);
                }
            }
            localStorage.setItem("farmerLoggedIn", "true");
        }
    }

    // Helper to clear auth
    function clearAuth() {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_KEY);
        localStorage.removeItem("farmerLoggedIn");
        localStorage.removeItem("farmerUserId");
        localStorage.removeItem("farmerUsername");
        localStorage.removeItem("farmerName");
        localStorage.removeItem("farmerMobile");
        localStorage.removeItem("farmerDistrict");
        localStorage.removeItem("farmerTaluka");
        localStorage.removeItem("farmerVillage");
        localStorage.removeItem("farmerAge");
        localStorage.removeItem("farmerAadhaar");
        localStorage.removeItem("farmerProfilePhoto");
    }

    const inFlightGets = new Map();

    // Core HTTP request wrapper
    async function request(endpoint, options = {}) {
        const url = endpoint.startsWith("http") ? endpoint : `${API_BASE_URL}${endpoint}`;
        const method = ((options.method) || "GET").toUpperCase();
        const headers = {
            "Content-Type": "application/json",
            "Accept": "application/json",
            ...options.headers
        };

        const token = getToken();
        if (token) {
            headers["Authorization"] = `Bearer ${token}`;
        }

        const dedupKey = (method === "GET" && !options.signal) ? `${token || ""}|${url}` : null;
        if (dedupKey && inFlightGets.has(dedupKey)) {
            return inFlightGets.get(dedupKey);
        }

        const execFetch = (async () => {
            const controller = (!options.signal && typeof AbortController !== "undefined") ? new AbortController() : null;
            const timeoutMs = options.timeoutMs || 25000;
            const timerId = controller ? setTimeout(() => controller.abort(), timeoutMs) : null;
            try {
                const response = await fetch(url, {
                    ...options,
                    headers,
                    signal: options.signal || (controller ? controller.signal : undefined)
                });

                if (response.status === 401) {
                    // Token expired or invalid
                    console.warn("[KisanSetu API] Unauthorized (401).");
                }

                const data = await response.json().catch(() => null);

                if (!response.ok) {
                    const message = (data && (data.message || data.error)) || `HTTP error! Status: ${response.status}`;
                    throw new Error(message);
                }

                return data;
            } catch (error) {
                if (!error || error.name !== "AbortError") {
                    console.warn(`[KisanSetu API] Request failed for ${endpoint}:`, error ? error.message : "Unknown error");
                }
                throw error;
            } finally {
                if (timerId !== null) clearTimeout(timerId);
            }
        })();

        if (dedupKey) {
            inFlightGets.set(dedupKey, execFetch);
            execFetch.finally(() => inFlightGets.delete(dedupKey)).catch(() => {});
        }
        return execFetch;
    }

    // Public API Object
    const KisanSetuAPI = {
        baseURL: API_BASE_URL,
        getToken,
        setAuth,
        clearAuth,
        isAuthenticated: () => !!getToken(),
        isLoggedIn: () => {
            const tok = getToken();
            return !!(tok && tok !== "demo-token-offline");
        },
        unwrap: (res) => {
            if (!res) return null;
            if (res.ok === true && res.data !== undefined) return res.data;
            if (res.ok === false || res.offlineOrError) return null;
            return res;
        },

        // 1. Authentication
        auth: {
            login: async (username, password) => {
                try {
                    const res = await request("/auth/login", {
                        method: "POST",
                        body: JSON.stringify({ username, password })
                    });
                    if (res && res.token) {
                        setAuth(res.token, res);
                    }
                    return res;
                } catch (err) {
                    // Offline fallback demo handler
                    if (username === "farmer" && password === "password123") {
                        const savedDemoPhoto = localStorage.getItem("kisanSetuPhoto_farmer");
                        const fallbackUser = {
                            userId: 1,
                            username: "farmer",
                            fullName: "Ramesh Patil",
                            role: "FARMER",
                            mobile: "9876543210",
                            district: "Pune",
                            taluka: "Haveli",
                            village: "Manchar",
                            age: 42,
                            profilePhotoUrl: !isLegacyDefaultPhoto(savedDemoPhoto) ? savedDemoPhoto : null,
                            message: "Demo login (offline mode)"
                        };
                        setAuth("demo-token-offline", fallbackUser);
                        return fallbackUser;
                    }
                    throw err;
                }
            },

            register: async (userData) => {
                const res = await request("/auth/register", {
                    method: "POST",
                    body: JSON.stringify(userData)
                });
                if (res && res.token) {
                    setAuth(res.token, res);
                }
                return res;
            },

            getMe: async () => {
                return request("/auth/me");
            },

            logout: async () => {
                try {
                    await request("/auth/logout", { method: "POST" });
                } finally {
                    clearAuth();
                }
            }
        },

        // 2. Farmer Profile
        farmer: {
            getProfile: async () => {
                const activeUsername = localStorage.getItem("farmerUsername") || "farmer";
                try {
                    const data = await request("/farmer/profile");
                    if (data) {
                        if (data.username) localStorage.setItem("farmerUsername", data.username);
                        if (data.fullName) localStorage.setItem("farmerName", data.fullName);
                        if (data.mobile) localStorage.setItem("farmerMobile", data.mobile);
                        if (data.district) localStorage.setItem("farmerDistrict", data.district);
                        if (data.taluka) localStorage.setItem("farmerTaluka", data.taluka);
                        if (data.village) localStorage.setItem("farmerVillage", data.village);
                        if (data.age !== undefined && data.age !== null) localStorage.setItem("farmerAge", String(data.age));

                        const uname = data.username || activeUsername;
                        if (!isLegacyDefaultPhoto(data.profilePhotoUrl)) {
                            localStorage.setItem("farmerProfilePhoto", data.profilePhotoUrl);
                            if (uname) localStorage.setItem("kisanSetuPhoto_" + uname, data.profilePhotoUrl);
                        } else {
                            data.profilePhotoUrl = null;
                            localStorage.removeItem("farmerProfilePhoto");
                            if (uname) localStorage.removeItem("kisanSetuPhoto_" + uname);
                        }
                    }
                    return data;
                } catch (err) {
                    // Fallback to scoped local storage values (no hardcoded personal photo)
                    const scopedPhoto = localStorage.getItem("farmerProfilePhoto") || localStorage.getItem("kisanSetuPhoto_" + activeUsername);
                    return {
                        fullName: localStorage.getItem("farmerName") || "Farmer",
                        username: activeUsername,
                        mobile: localStorage.getItem("farmerMobile") || "",
                        district: localStorage.getItem("farmerDistrict") || "Pune",
                        taluka: localStorage.getItem("farmerTaluka") || "",
                        village: localStorage.getItem("farmerVillage") || "",
                        age: parseInt(localStorage.getItem("farmerAge")) || null,
                        maskedAadhaar: "XXXX XXXX XXXX",
                        profilePhotoUrl: !isLegacyDefaultPhoto(scopedPhoto) ? scopedPhoto : null,
                        farmArea: 5.0,
                        currentCrop: "Onion"
                    };
                }
            },

            updateProfile: async (profileData) => {
                const activeUsername = localStorage.getItem("farmerUsername") || "";
                if (profileData.fullName) localStorage.setItem("farmerName", profileData.fullName);
                if (profileData.mobile) localStorage.setItem("farmerMobile", profileData.mobile);
                if (profileData.district) localStorage.setItem("farmerDistrict", profileData.district);
                if (profileData.taluka) localStorage.setItem("farmerTaluka", profileData.taluka);
                if (profileData.village) localStorage.setItem("farmerVillage", profileData.village);
                if (profileData.age !== undefined && profileData.age !== null) localStorage.setItem("farmerAge", String(profileData.age));
                if (profileData.profilePhotoUrl !== undefined) {
                    if (!isLegacyDefaultPhoto(profileData.profilePhotoUrl)) {
                        localStorage.setItem("farmerProfilePhoto", profileData.profilePhotoUrl);
                        if (activeUsername) localStorage.setItem("kisanSetuPhoto_" + activeUsername, profileData.profilePhotoUrl);
                    } else {
                        localStorage.removeItem("farmerProfilePhoto");
                        if (activeUsername) localStorage.removeItem("kisanSetuPhoto_" + activeUsername);
                    }
                }

                try {
                    const updated = await request("/farmer/profile", {
                        method: "PUT",
                        body: JSON.stringify(profileData)
                    });
                    return updated;
                } catch (err) {
                    return profileData;
                }
            }
        },

        // 3. Farm Information & Personalized Predictions
        farm: {
            getFarm: async () => {
                try {
                    const data = await request("/farmer/farm");
                    if (data) {
                        if (data.farmerName) localStorage.setItem("farmerName", data.farmerName);
                        if (data.mobile) localStorage.setItem("farmerMobile", data.mobile);
                        if (data.district) localStorage.setItem("farmerDistrict", data.district);
                        if (data.taluka) localStorage.setItem("farmerTaluka", data.taluka);
                        if (data.village) localStorage.setItem("farmerVillage", data.village);
                        if (data.farmName) localStorage.setItem("farmName", data.farmName);
                        if (data.totalArea != null) localStorage.setItem("farmArea", String(data.totalArea));
                        localStorage.setItem("kisanSetuFarmCache", JSON.stringify(data));
                    }
                    return data;
                } catch (err) {
                    const cached = localStorage.getItem("kisanSetuFarmCache");
                    if (cached) {
                        try { return JSON.parse(cached); } catch (e) {}
                    }
                    return { offlineOrError: true, error: err.message };
                }
            },

            saveFarm: async (farmData) => {
                const saved = await request("/farmer/farm", {
                    method: "POST",
                    body: JSON.stringify(farmData)
                });
                if (saved) {
                    if (saved.farmerName) localStorage.setItem("farmerName", saved.farmerName);
                    if (saved.mobile) localStorage.setItem("farmerMobile", saved.mobile);
                    if (saved.district) localStorage.setItem("farmerDistrict", saved.district);
                    if (saved.taluka) localStorage.setItem("farmerTaluka", saved.taluka);
                    if (saved.village) localStorage.setItem("farmerVillage", saved.village);
                    if (saved.farmName) localStorage.setItem("farmName", saved.farmName);
                    if (saved.totalArea != null) localStorage.setItem("farmArea", String(saved.totalArea));
                    localStorage.setItem("kisanSetuFarmCache", JSON.stringify(saved));
                    window.dispatchEvent(new CustomEvent("kisansetu-farm-updated", { detail: saved }));
                }
                return saved;
            },

            getPredictions: async (crop = "", months = null) => {
                const qp = new URLSearchParams();
                if (crop) qp.set("crop", crop);
                if (months) qp.set("months", String(months));
                const qs = qp.toString() ? `?${qp.toString()}` : "";
                return request(`/farmer/farm/predictions${qs}`);
            }
        },

        // 4. Crops & Crop History
        crops: {
            getAll: async () => {
                try {
                    return await request("/crops");
                } catch (err) {
                    return [
                        { id: 1, name: "Onion", localNameMr: "कांदा", localNameHi: "प्याज", category: "Cash Crop", season: "Rabi" },
                        { id: 2, name: "Soybean", localNameMr: "सोयाबीन", localNameHi: "सोयाबीन", category: "Oilseed", season: "Kharif" },
                        { id: 3, name: "Wheat", localNameMr: "गहू", localNameHi: "गेहूं", category: "Cereal", season: "Rabi" },
                        { id: 4, name: "Tomato", localNameMr: "टोमॅटो", localNameHi: "टमाटर", category: "Vegetable", season: "All Seasons" }
                    ];
                }
            },

            getHistory: async () => {
                return request("/farmer/crops/history");
            },

            addHistory: async (historyData) => {
                return request("/farmer/crops/history", {
                    method: "POST",
                    body: JSON.stringify(historyData)
                });
            }
        },

        // 5. Market Prices
        markets: {
            getAll: async (district) => {
                const query = district ? `?district=${encodeURIComponent(district)}` : "";
                return request(`/markets${query}`);
            },

            getCurrentPrices: async () => {
                try {
                    return await request("/market/prices/current");
                } catch (err) {
                    return [];
                }
            },

            getAnalysis: async (crop = "Onion", district = "Pune", months = 5, variety = "", sowingDate = "") => {
                try {
                    let query = `/market/analysis?crop=${encodeURIComponent(crop)}&district=${encodeURIComponent(district)}&months=${encodeURIComponent(months)}`;
                    if (variety) {
                        query += `&variety=${encodeURIComponent(variety)}`;
                    }
                    if (sowingDate) {
                        query += `&sowingDate=${encodeURIComponent(sowingDate)}`;
                    }
                    return await request(query);
                } catch (err) {
                    // Never fabricate fake historical prices when backend/data is unavailable
                    return {
                        cropName: crop,
                        district: district,
                        dataAvailable: false,
                        sufficientHistory: false,
                        forecastAvailable: false,
                        seasonalAnalysisAvailable: false,
                        priceStatusCode: "UNAVAILABLE",
                        recentTrendCode: "UNAVAILABLE",
                        demandStatusCode: "UNAVAILABLE",
                        supplyStatusCode: "INSUFFICIENT_DATA",
                        historicalSeries: [],
                        forecastSeries: [],
                        offlineOrError: true
                    };
                }
            },

            getSyncStatus: async () => {
                try {
                    return await request("/market/sync/status");
                } catch (err) {
                    return null;
                }
            },

            getAllWarehouseCrops: async () => {
                try {
                    return await request("/market/crops-all");
                } catch (err) {
                    return [];
                }
            },

            getDistrictProduction: async (district = "Pune", crop = "") => {
                try {
                    let q = `/market/production?district=${encodeURIComponent(district)}`;
                    if (crop) q += `&crop=${encodeURIComponent(crop)}`;
                    return await request(q);
                } catch (err) {
                    return [];
                }
            }
        },

        // 6. Government Schemes
        schemes: {
            getAll: async (category) => {
                try {
                    const query = category && category !== "all" ? `?category=${encodeURIComponent(category)}` : "";
                    return await request(`/schemes${query}`);
                } catch (err) {
                    return null; // Signals caller to retain default static cards
                }
            },

            getById: async (id) => {
                return request(`/schemes/${id}`);
            }
        },

        // 7. Crop Loss Applications
        cropLoss: {
            submit: async (appData) => {
                try {
                    return await request("/crop-loss/apply", {
                        method: "POST",
                        body: JSON.stringify(appData)
                    });
                } catch (err) {
                    // Offline fallback: simulate successful application
                    const ref = "KS-CLM-2026-" + Math.floor(1000 + Math.random() * 9000);
                    return {
                        id: Date.now(),
                        referenceNo: ref,
                        cropName: appData.cropName,
                        causeOfLoss: appData.causeOfLoss,
                        calamityDate: appData.calamityDate,
                        affectedArea: appData.affectedArea,
                        lossPercentage: appData.lossPercentage,
                        expectedCompensation: appData.affectedArea * 8500 * (appData.lossPercentage / 100),
                        status: "UNDER_REVIEW",
                        createdAt: new Date().toISOString()
                    };
                }
            },

            getMyApplications: async () => {
                try {
                    return await request("/crop-loss/my-applications");
                } catch (err) {
                    return [];
                }
            }
        },

        // 8. Crop Recommendation & Prediction
        recommendation: {
            getRecommendation: async (params = {}) => {
                const searchParams = new URLSearchParams();
                Object.keys(params).forEach(function(k) {
                    if (params[k] !== undefined && params[k] !== null && String(params[k]).trim() !== "") {
                        searchParams.set(k, String(params[k]));
                    }
                });
                return await request(`/recommendation?${searchParams.toString()}`);
            },

            predictPrice: async (crop = "Onion", district = "Pune", monthsAhead = 5) => {
                try {
                    return await request(`/recommendation/predict-price?crop=${encodeURIComponent(crop)}&district=${encodeURIComponent(district)}&monthsAhead=${monthsAhead}`);
                } catch (err) {
                    return { predictedModalPrice: 2400.0 };
                }
            }
        },
        // 7. Live Weather
        weather: {
            async getByDistrict(district) {
                const q = district ? `?district=${encodeURIComponent(district)}` : "";
                return await request(`/weather${q}`);
            }
        },

        // 8. Admin Data Management (Authenticated backend queries)
        adminData: {
            getCoverage: async () => request("/admin/data/coverage"),
            getImports: async () => request("/admin/data/imports"),
            retrySync: async (pages = 3) => request(`/admin/data/retry-sync?pages=${encodeURIComponent(pages)}`, { method: "POST" })
        }
    };

    window.KisanSetuAPI = KisanSetuAPI;

})(window);

