import { useState, useEffect } from "react";
import api from "../services/api";
import { useNavigate, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { GoogleLogin } from "@react-oauth/google";

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
const GOOGLE_CLIENT_ID = (import.meta.env.VITE_GOOGLE_CLIENT_ID || "")
  .trim()
  .replace(/^["']|["']$/g, "");

function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();

  const [mode, setMode] = useState("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [fullName, setFullName] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const queryParams = new URLSearchParams(location.search);
    const urlMode = queryParams.get("mode");
    if (urlMode === "signup" || urlMode === "login") {
      setMode(urlMode);
    }
  }, [location]);

  const saveSession = (authResponse, fallbackEmail = "") => {
    localStorage.setItem("token", authResponse.token);
    localStorage.setItem("email", authResponse.user?.email || fallbackEmail);
    if (authResponse.user?.id != null) {
      localStorage.setItem("userId", String(authResponse.user.id));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();

    const trimmedEmail = email.trim();
    const trimmedName = fullName.trim();
    if (!trimmedEmail || !password || (mode === "signup" && !trimmedName)) {
      toast.warning("Please fill in all required fields!");
      return;
    }

    if (!EMAIL_REGEX.test(trimmedEmail)) {
      toast.warning("Please enter a valid email address (e.g. name@example.com).");
      return;
    }

    setLoading(true);
    try {
      if (mode === "login") {
        const response = await api.post("/auth/login", { email: trimmedEmail, password });
        saveSession(response.data, trimmedEmail);
        toast.success("Successfully logged in!");
      } else {
        const response = await api.post("/auth/register", {
          fullName: trimmedName,
          email: trimmedEmail,
          password,
        });
        saveSession(response.data, trimmedEmail);
        toast.success("Registration successful! Welcome to RideShare.");
      }
      navigate("/dashboard");
    } catch (error) {
      console.error("Auth error:", error);
      toast.error(error.response?.data?.message || "Invalid email or password");
    } finally {
      setLoading(false);
    }
  };

  const handleGoogleCredential = async (credentialResponse) => {
    if (!credentialResponse?.credential) {
      toast.error("Google Sign-In failed: no credential received.");
      return;
    }

    setLoading(true);
    try {
      const response = await api.post("/auth/google-login", {
        idToken: credentialResponse.credential,
      });
      saveSession(response.data);
      toast.success("Signed in with Google!");
      navigate("/dashboard");
    } catch (error) {
      console.error("Google auth error:", error);
      toast.error(error.response?.data?.message || "Google authentication failed.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      className="d-flex justify-content-center align-items-center vh-100 animated-fade-in px-3"
      style={{ background: "var(--bg-base)" }}
    >
      <div className="glass-panel p-4 p-md-5 w-100" style={{ maxWidth: "450px" }}>
        <div className="text-center mb-4">
          <h2
            className="fw-extrabold mb-1"
            style={{ cursor: "pointer", letterSpacing: "-1px", color: "var(--text-primary)" }}
            onClick={() => navigate("/")}
          >
            🚗 <span style={{ color: "var(--accent)" }}>RideShare</span>
          </h2>
          <p className="small mb-0" style={{ color: "var(--text-muted-color)" }}>
            Ride-sharing portal for commuters
          </p>
        </div>

        <div className="apple-tabs mb-4">
          <button
            type="button"
            className={`tab-btn ${mode === "login" ? "active" : ""}`}
            onClick={() => {
              setMode("login");
              navigate("/login");
            }}
          >
            Sign In
          </button>
          <button
            type="button"
            className={`tab-btn ${mode === "signup" ? "active" : ""}`}
            onClick={() => {
              setMode("signup");
              navigate("/login?mode=signup");
            }}
          >
            Create Account
          </button>
        </div>

        <form onSubmit={handleSubmit}>
          {mode === "signup" && (
            <div className="mb-3">
              <label className="text-muted small mb-2 fw-medium">Full Name</label>
              <input
                type="text"
                className="form-control"
                placeholder="John Doe"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                required
              />
            </div>
          )}

          <div className="mb-3">
            <label className="text-muted small mb-2 fw-medium">Email Address</label>
            <input
              type="email"
              className="form-control"
              placeholder="john@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>

          <div className="mb-3">
            <label className="text-muted small mb-2 fw-medium">Password</label>
            <input
              type="password"
              className="form-control"
              placeholder="••••••••"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </div>

          <button type="submit" className="btn btn-primary w-100 py-3 mt-2" disabled={loading}>
            {loading ? (
              <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
            ) : null}
            {mode === "login" ? "Sign In" : "Register & Start"}
          </button>
        </form>

        <div className="d-flex align-items-center my-4" style={{ gap: "12px" }}>
          <div style={{ flex: 1, height: "1px", background: "var(--border)" }} />
          <span className="small" style={{ color: "var(--text-muted-color)", whiteSpace: "nowrap" }}>
            or continue with Google
          </span>
          <div style={{ flex: 1, height: "1px", background: "var(--border)" }} />
        </div>

        <div className="d-flex flex-column align-items-center">
          {GOOGLE_CLIENT_ID ? (
            <div style={{ pointerEvents: loading ? "none" : "auto", opacity: loading ? 0.6 : 1 }}>
              <GoogleLogin
                onSuccess={handleGoogleCredential}
                onError={() => toast.error("Google Sign-In was cancelled or failed.")}
                theme="outline"
                shape="rectangular"
                size="large"
                text={mode === "login" ? "signin_with" : "signup_with"}
                width="320"
              />
            </div>
          ) : (
            <p className="small text-muted mb-0 text-center">
              Google Sign-In is not configured.
            </p>
          )}
        </div>

        <div className="text-center mt-4">
          {mode === "login" ? (
            <p className="text-muted small mb-0">
              New here?{" "}
              <span
                className="text-primary fw-bold"
                style={{ cursor: "pointer" }}
                onClick={() => {
                  setMode("signup");
                  navigate("/login?mode=signup");
                }}
              >
                Create an account
              </span>
            </p>
          ) : (
            <p className="text-muted small mb-0">
              Already have an account?{" "}
              <span
                className="text-primary fw-bold"
                style={{ cursor: "pointer" }}
                onClick={() => {
                  setMode("login");
                  navigate("/login");
                }}
              >
                Sign in
              </span>
            </p>
          )}
        </div>
      </div>
    </div>
  );
}

export default LoginPage;
