import { useEffect, useState, useCallback } from "react";
import Navbar from "../components/Navbar";
import api, { formatDeparture } from "../services/api";
import { toast } from "react-toastify";
import { useNavigate } from "react-router-dom";

const STATUS_STYLE = {
  PENDING: { color: "#fbbf24", bg: "rgba(251,191,36,0.14)", border: "rgba(251,191,36,0.28)" },
  APPROVED: { color: "#4ade80", bg: "rgba(74,222,128,0.12)", border: "rgba(74,222,128,0.28)" },
  COMPLETED: { color: "#38bdf8", bg: "rgba(56,189,248,0.12)", border: "rgba(56,189,248,0.28)" },
  REJECTED: { color: "#f87171", bg: "rgba(248,113,113,0.12)", border: "rgba(248,113,113,0.28)" },
  CANCELLED: { color: "#94a3b8", bg: "rgba(148,163,184,0.12)", border: "rgba(148,163,184,0.28)" },
};

const RIDE_STATUS_STYLE = {
  ACTIVE: { color: "#4ade80", bg: "rgba(74,222,128,0.12)", border: "rgba(74,222,128,0.28)" },
  CANCELLED: { color: "#f87171", bg: "rgba(248,113,113,0.12)", border: "rgba(248,113,113,0.28)" },
};

function DriverBookingsPage() {
  const navigate = useNavigate();
  const [bookings, setBookings] = useState([]);
  const [myRides, setMyRides] = useState([]);
  const [loading, setLoading] = useState(false);
  const [actionLoading, setActionLoading] = useState(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const [bookingsRes, ridesRes] = await Promise.all([
        api.get("/bookings/driver", { params: { page: 0, size: 50 } }),
        api.get("/rides/mine", { params: { page: 0, size: 50 } }),
      ]);
      setBookings(Array.isArray(bookingsRes.data?.content) ? bookingsRes.data.content : []);
      setMyRides(Array.isArray(ridesRes.data?.content) ? ridesRes.data.content : []);
    } catch (error) {
      console.error("Fetch driver data error:", error);
      toast.error(error.response?.data?.message || "Failed to load driver rides and requests!");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const runAction = async (bookingId, action, successMessage) => {
    setActionLoading(`${action}-${bookingId}`);
    try {
      const response = await api.put(`/bookings/${bookingId}/${action}`);
      toast.success(successMessage);
      setBookings((prev) => prev.map((b) => (b.id === bookingId ? response.data : b)));
    } catch (error) {
      console.error(`${action} error:`, error);
      toast.error(error.response?.data?.message || `Failed to ${action} booking.`);
      await fetchData();
    } finally {
      setActionLoading(null);
    }
  };

  const cancelRide = async (ride) => {
    const confirmed = window.confirm(
      `Cancel the ride "${ride.source} → ${ride.destination}"? Its pending and approved bookings will also be cancelled.`
    );
    if (!confirmed) return;

    setActionLoading(`cancel-ride-${ride.id}`);
    try {
      await api.put(`/rides/${ride.id}/cancel`);
      toast.success("Ride cancelled and its active bookings have been cancelled.");
      await fetchData();
    } catch (error) {
      console.error("Cancel ride error:", error);
      toast.error(error.response?.data?.message || "Failed to cancel ride.");
    } finally {
      setActionLoading(null);
    }
  };

  const pendingCount = bookings.filter((b) => b.bookingStatus === "PENDING").length;

  return (
    <div className="min-vh-100 d-flex flex-column" style={{ background: "var(--bg-base)" }}>
      <Navbar />

      <div className="page-header">
        <div className="container d-flex justify-content-between align-items-center flex-wrap gap-3">
          <div>
            <h2>🚗 My Rides &amp; Booking Requests</h2>
            <p>Manage your published rides and respond to passenger requests</p>
          </div>
          <div className="d-flex gap-2 align-items-center">
            {pendingCount > 0 && (
              <span
                className="badge rounded-pill px-3 py-2"
                style={{
                  background: "#fef3c7",
                  color: "#92400e",
                  border: "1px solid #fde68a",
                  fontSize: "13px",
                }}
              >
                ⏳ {pendingCount} Pending
              </span>
            )}
            <button
              className="btn btn-secondary"
              onClick={fetchData}
              disabled={loading}
              style={{ fontSize: "13px" }}
            >
              {loading ? <span className="spinner-border spinner-border-sm me-1" /> : "↻ "} Refresh
            </button>
          </div>
        </div>
      </div>

      <div className="container my-5 animated-fade-in flex-grow-1">
        {loading ? (
          <div className="text-center py-5">
            <div className="spinner-border text-primary" role="status" />
            <p className="mt-3" style={{ color: "var(--text-muted-color)" }}>Loading your rides and requests...</p>
          </div>
        ) : (
          <>
            {/* My Published Rides */}
            <div className="mb-5">
              <div className="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
                <h4 className="fw-bold mb-0" style={{ color: "var(--text-primary)" }}>
                  My Published Rides
                </h4>
                <button className="btn btn-success btn-sm" onClick={() => navigate("/create-ride")}>
                  + Offer a New Ride
                </button>
              </div>

              {myRides.length === 0 ? (
                <div className="glass-panel p-4 text-center" style={{ color: "var(--text-muted-color)" }}>
                  You haven&apos;t published any rides yet.
                </div>
              ) : (
                <div className="row g-3">
                  {myRides.map((ride) => {
                    const rideStatus = ride.status || "ACTIVE";
                    const rideStyle = RIDE_STATUS_STYLE[rideStatus] || RIDE_STATUS_STYLE.ACTIVE;
                    const departure = formatDeparture(ride.departureTime);
                    const rideDeparted = ride.departureTime && new Date(ride.departureTime) <= new Date();

                    return (
                      <div key={ride.id} className="col-md-6 col-lg-4">
                        <div
                          className="glass-panel h-100 p-4 d-flex flex-column"
                          style={{ borderLeft: `4px solid ${rideStyle.color}` }}
                        >
                          <div className="d-flex justify-content-between align-items-center mb-2">
                            <span style={{ color: "var(--text-dim)", fontSize: "12px" }}>
                              Ride #{ride.id}
                            </span>
                            <span
                              className="badge px-3 py-2 rounded-pill"
                              style={{
                                background: rideStyle.bg,
                                color: rideStyle.color,
                                border: `1px solid ${rideStyle.border}`,
                                fontSize: "11px",
                                fontWeight: "600",
                              }}
                            >
                              {rideStatus}
                            </span>
                          </div>

                          <h6 className="fw-bold mb-2" style={{ color: "var(--text-primary)" }}>
                            {ride.source} → {ride.destination}
                          </h6>

                          <div className="d-flex flex-column gap-1 mb-3 small flex-grow-1" style={{ color: "var(--text-muted-color)" }}>
                            <div>📅 {departure.date}, {departure.time}</div>
                            <div>🚘 {ride.vehicleName}</div>
                            <div>💺 {ride.availableSeats} seat(s) available · ₹ {Number(ride.pricePerSeat).toFixed(2)}</div>
                          </div>

                          {rideStatus === "ACTIVE" ? (
                            <div className="mt-auto">
                              {rideDeparted && (
                                <div className="small mb-2 text-center" style={{ color: "var(--text-dim)" }}>
                                  Departed rides cannot be cancelled.
                                </div>
                              )}
                              <button
                                className="btn btn-danger btn-sm w-100"
                                disabled={actionLoading !== null || rideDeparted}
                                onClick={() => cancelRide(ride)}
                              >
                                {actionLoading === `cancel-ride-${ride.id}` ? (
                                  <span className="spinner-border spinner-border-sm me-1" />
                                ) : null}
                                Cancel Ride
                              </button>
                            </div>
                          ) : (
                            <div
                              className="text-center py-2 rounded-3 mt-auto small fw-semibold"
                              style={{
                                background: rideStyle.bg,
                                border: `1px solid ${rideStyle.border}`,
                                color: rideStyle.color,
                              }}
                            >
                              Ride Cancelled
                            </div>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Incoming Booking Requests */}
            <h4 className="fw-bold mb-3" style={{ color: "var(--text-primary)" }}>
              Passenger Booking Requests
            </h4>

            {bookings.length === 0 ? (
              <div className="glass-panel p-5 text-center mx-auto" style={{ maxWidth: "580px" }}>
                <div style={{ fontSize: "52px", marginBottom: "16px" }}>📭</div>
                <h5 className="fw-bold mb-2" style={{ color: "var(--text-primary)" }}>No Booking Requests Yet</h5>
                <p style={{ color: "var(--text-muted-color)" }} className="mb-0">
                  When passengers request seats on your rides, they will appear here.
                </p>
              </div>
            ) : (
              <>
                <div className="row g-3 mb-4">
                  <div className="col-6 col-md-3">
                    <div className="stat-pill">
                      <span className="stat-number" style={{ color: "#fbbf24" }}>
                        {bookings.filter((b) => b.bookingStatus === "PENDING").length}
                      </span>
                      <span className="stat-label">Pending</span>
                    </div>
                  </div>
                  <div className="col-6 col-md-3">
                    <div className="stat-pill">
                      <span className="stat-number" style={{ color: "#4ade80" }}>
                        {bookings.filter((b) => b.bookingStatus === "APPROVED").length}
                      </span>
                      <span className="stat-label">Approved</span>
                    </div>
                  </div>
                  <div className="col-6 col-md-3">
                    <div className="stat-pill">
                      <span className="stat-number" style={{ color: "#38bdf8" }}>
                        {bookings.filter((b) => b.bookingStatus === "COMPLETED").length}
                      </span>
                      <span className="stat-label">Completed</span>
                    </div>
                  </div>
                  <div className="col-6 col-md-3">
                    <div className="stat-pill">
                      <span className="stat-number" style={{ color: "#f87171" }}>
                        {bookings.filter((b) => b.bookingStatus === "REJECTED" || b.bookingStatus === "CANCELLED").length}
                      </span>
                      <span className="stat-label">Rejected / Cancelled</span>
                    </div>
                  </div>
                </div>

                <div className="row g-4">
                  {bookings.map((booking) => {
                    const status = booking.bookingStatus;
                    const style = STATUS_STYLE[status] || STATUS_STYLE.PENDING;
                    const departure = formatDeparture(booking.departureTime);
                    const hasDeparted = booking.departureTime && new Date(booking.departureTime) <= new Date();

                    return (
                      <div key={booking.id} className="col-md-6 col-lg-4">
                        <div
                          className="glass-panel h-100 p-4 d-flex flex-column"
                          style={{ borderLeft: `4px solid ${style.color}` }}
                        >
                          <div className="d-flex justify-content-between align-items-center mb-3">
                            <span style={{ color: "var(--text-dim)", fontSize: "12px" }}>
                              Request #{booking.id}
                            </span>
                            <span
                              className="badge px-3 py-2 rounded-pill"
                              style={{
                                background: style.bg,
                                color: style.color,
                                border: `1px solid ${style.border}`,
                                fontSize: "11px",
                                fontWeight: "600",
                              }}
                            >
                              {status}
                            </span>
                          </div>

                          <div className="d-flex align-items-center gap-2 mb-3">
                            <div
                              style={{
                                width: "38px",
                                height: "38px",
                                borderRadius: "50%",
                                background: "linear-gradient(135deg, #14b8a6, #06b6d4)",
                                display: "flex",
                                alignItems: "center",
                                justifyContent: "center",
                                fontSize: "18px",
                                flexShrink: 0,
                              }}
                            >
                              👤
                            </div>
                            <div>
                              <div className="fw-semibold" style={{ color: "var(--text-primary)", fontSize: "14px" }}>
                                {booking.passengerName}
                              </div>
                              <div style={{ color: "var(--text-dim)", fontSize: "11px" }}>Passenger</div>
                            </div>
                          </div>

                          <div className="route-box mb-3">
                            <div className="d-flex align-items-center gap-2 mb-2">
                              <span style={{ color: "var(--accent)", fontSize: "10px" }}>●</span>
                              <span style={{ color: "var(--text-primary)", fontSize: "13px", fontWeight: "500" }}>
                                {booking.source}
                              </span>
                            </div>
                            <div style={{ color: "var(--text-dim)", fontSize: "10px", marginLeft: "18px", marginBottom: "4px" }}>↓</div>
                            <div className="d-flex align-items-center gap-2">
                              <span style={{ color: "#4ade80", fontSize: "10px" }}>●</span>
                              <span style={{ color: "var(--text-primary)", fontSize: "13px", fontWeight: "500" }}>
                                {booking.destination}
                              </span>
                            </div>
                          </div>

                          <div className="d-flex flex-column gap-2 mb-3 flex-grow-1" style={{ fontSize: "13px", color: "var(--text-muted-color)" }}>
                            <div>
                              📅 <strong style={{ color: "var(--text-secondary)" }}>Departure:</strong>{" "}
                              <span style={{ color: "var(--text-primary)" }}>{departure.date}, {departure.time}</span>
                            </div>
                            <div>
                              💺 <strong style={{ color: "var(--text-secondary)" }}>Seats:</strong>{" "}
                              <span style={{ color: "var(--text-primary)" }}>{booking.seatsBooked}</span>
                            </div>
                            <div>
                              💰 <strong style={{ color: "var(--text-secondary)" }}>Total:</strong>{" "}
                              <span className="fw-bold" style={{ color: "#d97706" }}>
                                ₹ {Number(booking.totalPrice).toFixed(2)}
                              </span>
                            </div>
                          </div>

                          {status === "PENDING" && (
                            <div className="d-flex gap-2 mt-auto">
                              <button
                                className="btn btn-success flex-grow-1 py-2"
                                disabled={actionLoading !== null}
                                onClick={() => runAction(booking.id, "approve", "Booking approved!")}
                                style={{ fontSize: "13px" }}
                              >
                                {actionLoading === `approve-${booking.id}` ? (
                                  <span className="spinner-border spinner-border-sm me-1" />
                                ) : "✓ "}
                                Accept
                              </button>
                              <button
                                className="btn btn-danger flex-grow-1 py-2"
                                disabled={actionLoading !== null}
                                onClick={() => runAction(booking.id, "reject", "Booking rejected and seats restored.")}
                                style={{ fontSize: "13px" }}
                              >
                                {actionLoading === `reject-${booking.id}` ? (
                                  <span className="spinner-border spinner-border-sm me-1" />
                                ) : "✗ "}
                                Reject
                              </button>
                            </div>
                          )}

                          {status === "APPROVED" && (
                            <div className="mt-auto">
                              {!hasDeparted && (
                                <div className="small mb-2 text-center" style={{ color: "var(--text-dim)" }}>
                                  Can be marked completed after departure time.
                                </div>
                              )}
                              <div className="d-flex gap-2">
                                <button
                                  className="btn btn-primary flex-grow-1 py-2"
                                  disabled={actionLoading !== null || !hasDeparted}
                                  title={!hasDeparted ? "Available after ride departure time" : ""}
                                  onClick={() => runAction(booking.id, "complete", "Ride marked as completed!")}
                                  style={{ fontSize: "13px" }}
                                >
                                  {actionLoading === `complete-${booking.id}` ? (
                                    <span className="spinner-border spinner-border-sm me-1" />
                                  ) : "✓ "}
                                  Mark Completed
                                </button>
                                <button
                                  className="btn btn-secondary py-2 px-3"
                                  disabled={actionLoading !== null}
                                  onClick={() => runAction(booking.id, "cancel", "Booking cancelled and seats restored.")}
                                  style={{ fontSize: "13px" }}
                                >
                                  Cancel
                                </button>
                              </div>
                            </div>
                          )}

                          {(status === "COMPLETED" || status === "REJECTED" || status === "CANCELLED") && (
                            <div
                              className="text-center py-2 rounded-3 mt-auto"
                              style={{
                                background: style.bg,
                                border: `1px solid ${style.border}`,
                                color: style.color,
                                fontSize: "13px",
                                fontWeight: "600",
                              }}
                            >
                              {status}
                            </div>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </>
            )}
          </>
        )}
      </div>

      <footer className="text-center py-4 border-top text-muted small">
        RideShare © 2026.
      </footer>
    </div>
  );
}

export default DriverBookingsPage;
