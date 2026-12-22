import { useCallback, useEffect, useState } from "react";
import api, { formatDeparture } from "../services/api";
import Navbar from "../components/Navbar";
import { toast } from "react-toastify";
import { useNavigate } from "react-router-dom";

const COMMON_CITIES = [
  "Gurgaon", "Noida", "Delhi", "Faridabad", "Ghaziabad",
  "Bengaluru", "Mumbai", "Pune", "Hyderabad", "Chennai",
  "Kolkata", "Ahmedabad", "Chandigarh", "Jaipur", "Lucknow"
];

function DashboardPage() {
  const navigate = useNavigate();
  const [rides, setRides] = useState([]);
  const [pageInfo, setPageInfo] = useState({ page: 0, totalPages: 0, totalElements: 0 });
  const [loading, setLoading] = useState(false);
  const [source, setSource] = useState("");
  const [destination, setDestination] = useState("");
  const [date, setDate] = useState("");
  const [minSeats, setMinSeats] = useState("");
  const [maxPrice, setMaxPrice] = useState("");
  const [bookingLoading, setBookingLoading] = useState(null);
  const [selectedRide, setSelectedRide] = useState(null);
  const currentUserEmail = localStorage.getItem("email") || "";

  const uniqueSources = [...new Set([...COMMON_CITIES, ...rides.map((r) => r.source).filter(Boolean)])];
  const uniqueDestinations = [...new Set([...COMMON_CITIES, ...rides.map((r) => r.destination).filter(Boolean)])];

  const fetchRides = useCallback(async (targetPage = 0, overrides = null) => {
    setLoading(true);
    try {
      const filters = overrides || { source, destination, date, minSeats, maxPrice };
      const params = { page: targetPage, size: 10 };
      if (filters.source?.trim()) params.source = filters.source.trim();
      if (filters.destination?.trim()) params.destination = filters.destination.trim();
      if (filters.date) params.date = filters.date;
      if (filters.minSeats) params.minSeats = Number(filters.minSeats);
      if (filters.maxPrice) params.maxPrice = Number(filters.maxPrice);

      const response = await api.get("/rides/search", { params });
      const data = response.data;
      const items = Array.isArray(data?.content) ? data.content : [];
      setRides(items);
      setPageInfo({
        page: data?.page ?? targetPage,
        totalPages: data?.totalPages ?? 0,
        totalElements: data?.totalElements ?? items.length,
      });
      setSelectedRide(items.length > 0 ? items[0] : null);
    } catch (error) {
      console.error("Fetch rides error:", error);
      toast.error(error.response?.data?.message || "Failed to load rides!");
    } finally {
      setLoading(false);
    }
  }, [source, destination, date, minSeats, maxPrice]);

  useEffect(() => {
    fetchRides(0, {});
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const bookRide = async (rideId) => {
    setBookingLoading(rideId);
    try {
      await api.post("/bookings", {
        rideId,
        seatsBooked: 1,
      });
      toast.success("Seat request sent! Waiting for the driver's approval. Track it in My Bookings.");
      setRides((prev) =>
        prev.map((r) => (r.id === rideId ? { ...r, availableSeats: r.availableSeats - 1 } : r))
      );
      if (selectedRide && selectedRide.id === rideId) {
        setSelectedRide((prev) => ({ ...prev, availableSeats: prev.availableSeats - 1 }));
      }
    } catch (error) {
      console.error("Booking error:", error);
      toast.error(error.response?.data?.message || "Seat request failed. Please refresh and try again.");
    } finally {
      setBookingLoading(null);
    }
  };

  const handleReset = () => {
    setSource("");
    setDestination("");
    setDate("");
    setMinSeats("");
    setMaxPrice("");
    fetchRides(0, {});
  };

  return (
    <div className="min-vh-100 d-flex flex-column" style={{ background: "var(--dark-gradient)" }}>
      <Navbar />

      <div className="page-header">
        <div className="container">
          <h2>🔍 Find Your Next Ride</h2>
          <p>Commute efficiently, share expenses, and reduce carbon emissions.</p>
        </div>
      </div>

      <div className="container my-5 animated-fade-in">
        <div className="row justify-content-center">
          <div className="col-lg-10 col-xl-9">
            <div className="glass-panel p-4 mb-4">
              <h5 className="fw-bold mb-3" style={{ color: "var(--text-primary)" }}>🔍 Search Filters</h5>
              <div className="row g-2">
                <div className="col-md-4">
                  <input
                    className="form-control"
                    placeholder="Leaving from (e.g. Gurgaon)"
                    value={source}
                    onChange={(e) => setSource(e.target.value)}
                    list="sources-list"
                  />
                  <datalist id="sources-list">
                    {uniqueSources.map((city) => (
                      <option key={city} value={city} />
                    ))}
                  </datalist>
                </div>
                <div className="col-md-4">
                  <input
                    className="form-control"
                    placeholder="Going to (e.g. Noida)"
                    value={destination}
                    onChange={(e) => setDestination(e.target.value)}
                    list="destinations-list"
                  />
                  <datalist id="destinations-list">
                    {uniqueDestinations.map((city) => (
                      <option key={city} value={city} />
                    ))}
                  </datalist>
                </div>
                <div className="col-md-4">
                  <input
                    type="date"
                    className="form-control"
                    value={date}
                    onChange={(e) => setDate(e.target.value)}
                    aria-label="Travel date"
                  />
                </div>
                <div className="col-md-4">
                  <input
                    type="number"
                    min="1"
                    max="8"
                    className="form-control"
                    placeholder="Min seats"
                    value={minSeats}
                    onChange={(e) => setMinSeats(e.target.value)}
                  />
                </div>
                <div className="col-md-4">
                  <input
                    type="number"
                    min="0"
                    className="form-control"
                    placeholder="Max price (₹)"
                    value={maxPrice}
                    onChange={(e) => setMaxPrice(e.target.value)}
                  />
                </div>
                <div className="col-md-4 d-grid">
                  <button className="btn btn-primary" onClick={() => fetchRides(0)}>
                    Search Rides
                  </button>
                </div>
              </div>
              <div className="d-flex justify-content-between align-items-center mt-3">
                <button className="btn btn-secondary py-2 px-3" onClick={handleReset}>
                  Reset Filters
                </button>
                <button className="btn btn-success py-2 px-3" onClick={() => navigate("/create-ride")}>
                  + Offer a Ride
                </button>
              </div>
            </div>

            <h4 className="fw-bold mb-3 d-flex justify-content-between align-items-center" style={{ color: "var(--text-primary)" }}>
              <span>Available Journeys</span>
              <span className="badge bg-secondary fs-6 rounded-pill">{pageInfo.totalElements} Found</span>
            </h4>

            {loading ? (
              <div className="text-center py-5">
                <div className="spinner-border text-primary" role="status"></div>
                <p className="text-muted mt-2">Scanning available journeys...</p>
              </div>
            ) : rides.length === 0 ? (
              <div className="glass-panel p-5 text-center text-muted">
                <h3>📭 No Rides Available</h3>
                <p>Be the first to offer a ride along this route!</p>
                <button className="btn btn-success mt-2" onClick={() => navigate("/create-ride")}>
                  Offer a Ride
                </button>
              </div>
            ) : (
              <div className="d-flex flex-column gap-3">
                {rides.map((ride) => {
                  const isSelected = selectedRide && selectedRide.id === ride.id;
                  const departure = formatDeparture(ride.departureTime);
                  const isOwnRide = ride.driverEmail && ride.driverEmail.toLowerCase() === currentUserEmail.toLowerCase();

                  return (
                    <div
                      key={ride.id}
                      className={`glass-panel p-3 border-start border-4 ${isSelected ? "border-primary" : "border-secondary border-opacity-25"}`}
                      style={{
                        cursor: "pointer",
                        background: isSelected ? "var(--bg-card-hover)" : "var(--bg-card)",
                      }}
                      onClick={() => setSelectedRide(ride)}
                    >
                      <div className="d-flex justify-content-between align-items-start mb-2">
                        <h5 className="fw-bold mb-0" style={{ color: "var(--text-primary)" }}>
                          🚗 {ride.source} → {ride.destination}
                        </h5>
                        <span className="fs-5 fw-bold" style={{ color: "#d97706" }}>
                          ₹ {Number(ride.pricePerSeat).toFixed(2)}
                        </span>
                      </div>

                      <div className="row g-2 mb-3 small" style={{ color: "var(--text-muted-color)" }}>
                        <div className="col-6 col-sm-3">
                          👤 <strong style={{ color: "var(--text-secondary)" }}>Driver:</strong>{" "}
                          <span style={{ color: "var(--text-primary)" }}>{ride.driverName}</span>
                        </div>
                        <div className="col-6 col-sm-3">
                          🚘 <strong style={{ color: "var(--text-secondary)" }}>Vehicle:</strong>{" "}
                          <span style={{ color: "var(--text-primary)" }}>{ride.vehicleName}</span>
                        </div>
                        <div className="col-6 col-sm-3">
                          📅 <strong style={{ color: "var(--text-secondary)" }}>Date:</strong>{" "}
                          <span style={{ color: "var(--text-primary)" }}>{departure.date}</span>
                        </div>
                        <div className="col-6 col-sm-3">
                          🕒 <strong style={{ color: "var(--text-secondary)" }}>Time:</strong>{" "}
                          <span style={{ color: "var(--text-primary)" }}>{departure.time}</span>
                        </div>
                      </div>

                      <div className="d-flex justify-content-between align-items-center">
                        <span
                          className={`badge ${ride.availableSeats > 0 ? "bg-success" : "bg-danger"} bg-opacity-20 text-${ride.availableSeats > 0 ? "success" : "danger"} border border-${ride.availableSeats > 0 ? "success" : "danger"} border-opacity-25 py-2 px-3`}
                        >
                          💺 {ride.availableSeats} Seats Left
                        </span>
                        {isOwnRide ? (
                          <span
                            className="badge rounded-pill py-2 px-3"
                            style={{
                              background: "#e0f2fe",
                              color: "#0369a1",
                              border: "1px solid #bae6fd",
                              fontSize: "12px",
                              fontWeight: "600",
                            }}
                          >
                            🚗 Your Ride
                          </span>
                        ) : (
                          <button
                            className="btn btn-primary btn-sm"
                            disabled={bookingLoading === ride.id || ride.availableSeats <= 0}
                            onClick={(e) => {
                              e.stopPropagation();
                              bookRide(ride.id);
                            }}
                          >
                            {bookingLoading === ride.id ? (
                              <span className="spinner-border spinner-border-sm me-1"></span>
                            ) : null}
                            {ride.availableSeats > 0 ? "Request Seat" : "Sold Out"}
                          </button>
                        )}
                      </div>
                    </div>
                  );
                })}

                {pageInfo.totalPages > 1 && (
                  <div className="d-flex justify-content-center align-items-center gap-3 mt-3">
                    <button
                      className="btn btn-secondary btn-sm"
                      disabled={pageInfo.page <= 0}
                      onClick={() => fetchRides(pageInfo.page - 1)}
                    >
                      ← Previous
                    </button>
                    <span className="small" style={{ color: "var(--text-muted-color)" }}>
                      Page {pageInfo.page + 1} of {pageInfo.totalPages}
                    </span>
                    <button
                      className="btn btn-secondary btn-sm"
                      disabled={pageInfo.page + 1 >= pageInfo.totalPages}
                      onClick={() => fetchRides(pageInfo.page + 1)}
                    >
                      Next →
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

export default DashboardPage;
