// =========================================================
// KISANSETU LOGIN & AUTHENTICATION JAVASCRIPT
// Handles Farmer Login with Spring Boot 2.7.x REST API + JWT
// Graceful fallback to local demo mode if backend is starting up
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
        farmerLoginForm.addEventListener("submit", async function (event) {
            event.preventDefault();

            const usernameInput = farmerLoginForm.querySelector('[name="username"]');
            const passwordInput = farmerLoginForm.querySelector('[name="password"]');

            const username = usernameInput ? usernameInput.value.trim() : "";
            const password = passwordInput ? passwordInput.value.trim() : "";

            function tMsg(key, fallback) {
                return typeof window.getTranslation === "function" ? window.getTranslation(key, fallback) : fallback;
            }

            // Empty field validation
            if (!username) {
                showMessage(tMsg("msgEnterUsername", "Please enter your username."), true);
                if (usernameInput) usernameInput.focus();
                return;
            }

            if (!password) {
                showMessage(tMsg("msgEnterPassword", "Please enter your password."), true);
                if (passwordInput) passwordInput.focus();
                return;
            }

            const submitBtn = farmerLoginForm.querySelector('button[type="submit"]');
            const originalBtnText = submitBtn ? submitBtn.innerHTML : tMsg("login", "Login");
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = '<span>' + tMsg("msgLoggingIn", "Logging in...") + '</span> <i class="bi bi-hourglass-split"></i>';
            }

            try {
                // Call KisanSetu Spring Boot Backend API
                if (window.KisanSetuAPI && window.KisanSetuAPI.auth) {
                    const authRes = await window.KisanSetuAPI.auth.login(username, password);
                    showMessage(tMsg("msgLoginSuccess", "Login successful! Redirecting to Dashboard..."), false);
                    setTimeout(function () {
                        window.location.href = "farmer/dashboard.html";
                    }, 500);
                } else {
                    // Fallback
                    localStorage.setItem("farmerLoggedIn", "true");
                    localStorage.setItem("farmerName", "Ramesh Patil");
                    showMessage(tMsg("msgLoginSuccess", "Login successful! Redirecting..."), false);
                    setTimeout(function () {
                        window.location.href = "farmer/dashboard.html";
                    }, 500);
                }
            } catch (error) {
                // Check if demo credentials work locally when backend is unreachable
                if (
                    (username.toLowerCase() === "farmer" && (password === "password123" || password === "farmer123")) ||
                    (username.toLowerCase() === "kisan" && password === "kisan123")
                ) {
                    const demoKey = username.toLowerCase();
                    localStorage.removeItem("farmerProfilePhoto");
                    localStorage.setItem("farmerLoggedIn", "true");
                    localStorage.setItem("farmerUsername", demoKey);
                    localStorage.setItem("farmerName", "Ramesh Patil");
                    localStorage.setItem("farmerDistrict", "Pune");
                    localStorage.setItem("farmerTaluka", "Haveli");
                    const savedDemoPhoto = localStorage.getItem("kisanSetuPhoto_" + demoKey);
                    if (savedDemoPhoto && !savedDemoPhoto.includes("farmer-profile.jpg")) {
                        localStorage.setItem("farmerProfilePhoto", savedDemoPhoto);
                    }
                    showMessage(tMsg("msgLoginSuccessDemo", "Login successful (Demo Mode)! Redirecting to Dashboard..."), false);
                    setTimeout(function () {
                        window.location.href = "farmer/dashboard.html";
                    }, 600);
                    return;
                }

                showMessage(error.message || tMsg("msgInvalidCreds", "Invalid username or password. (Demo: farmer / password123)"), true);
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = originalBtnText;
                }
            }
        });
    }
});
