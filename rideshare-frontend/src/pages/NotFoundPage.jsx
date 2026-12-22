import { useNavigate } from "react-router-dom";

function NotFoundPage() {
  const navigate = useNavigate();
  const isAuthenticated = Boolean(localStorage.getItem("token"));

  return (
    <div
      className="min-vh-100 d-flex justify-content-center align-items-center p-4"
      style={{ background: "var(--bg-base)" }}
    >
      <div className="glass-panel p-5 text-center" style={{ maxWidth: "480px" }}>
        <div style={{ fontSize: "56px" }} className="mb-2">404</div>
        <h2 className="fw-bold mb-2" style={{ color: "var(--text-primary)" }}>
          Page Not Found
        </h2>
        <p className="mb-4" style={{ color: "var(--text-muted-color)" }}>
          The route you tried to open does not exist or may have moved.
        </p>
        <div className="d-flex justify-content-center gap-2">
          <button
            className="btn btn-primary px-4"
            onClick={() => navigate(isAuthenticated ? "/dashboard" : "/")}
          >
            {isAuthenticated ? "Back to Dashboard" : "Go Home"}
          </button>
          <button className="btn btn-secondary px-4" onClick={() => navigate(-1)}>
            Go Back
          </button>
        </div>
      </div>
    </div>
  );
}

export default NotFoundPage;
