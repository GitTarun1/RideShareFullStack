import axios from "axios";

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080",
});

api.interceptors.request.use(
  (config) => {
    const requestUrl = config.url || "";
    const isAuthAttempt = requestUrl.startsWith("/auth/");
    const token = localStorage.getItem("token");
    if (token && !isAuthAttempt) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    if (status === 429) {
      const retryAfter = error.response.headers?.["retry-after"];
      const friendlyMessage = retryAfter
        ? `Too many requests. Please wait ${retryAfter} second(s) and try again.`
        : "Too many requests. Please slow down and try again shortly.";
      error.response.data = {
        ...(error.response.data || {}),
        message: friendlyMessage,
      };
      return Promise.reject(error);
    }

    const requestUrl = error.config?.url || "";
    const isAuthAttempt = requestUrl.startsWith("/auth/");
    if (status === 401 && !isAuthAttempt) {
      localStorage.removeItem("token");
      localStorage.removeItem("email");
      localStorage.removeItem("userId");
      if (window.location.pathname !== "/login") {
        window.location.href = "/login";
      }
    }
    return Promise.reject(error);
  }
);

export function formatDeparture(isoDateTime) {
  if (!isoDateTime) return { date: "—", time: "—" };
  const parsed = new Date(isoDateTime);
  if (Number.isNaN(parsed.getTime())) {
    return { date: isoDateTime, time: "—" };
  }
  return {
    date: parsed.toLocaleDateString(undefined, {
      year: "numeric",
      month: "short",
      day: "numeric",
    }),
    time: parsed.toLocaleTimeString(undefined, {
      hour: "2-digit",
      minute: "2-digit",
    }),
  };
}

export default api;
