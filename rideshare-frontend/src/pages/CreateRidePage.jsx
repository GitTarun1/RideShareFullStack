import { useState } from "react";
import api from "../services/api";
import Navbar from "../components/Navbar";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";

function CreateRidePage() {
  const navigate = useNavigate();

  const [source, setSource] = useState("");
  const [destination, setDestination] = useState("");
  const [availableSeats, setAvailableSeats] = useState("");
  const [pricePerSeat, setPricePerSeat] = useState("");
  const [vehicleName, setVehicleName] = useState("");
  const [departureDate, setDepartureDate] = useState("");
  const [departureTime, setDepartureTime] = useState("");
  const [loading, setLoading] = useState(false);

  const createRide = async (e) => {
    e.preventDefault();

    if (!source || !destination || !availableSeats || !pricePerSeat || !vehicleName || !departureDate || !departureTime) {
      toast.warning("Please fill in all the details!");
      return;
    }

    setLoading(true);
    try {
      await api.post("/rides", {
        source: source.trim(),
        destination: destination.trim(),
        availableSeats: parseInt(availableSeats, 10),
        pricePerSeat: Number(pricePerSeat),
        vehicleName: vehicleName.trim(),
        departureTime: `${departureDate}T${departureTime}:00`,
      });

      toast.success("Ride offered successfully!");
      navigate("/dashboard");
    } catch (error) {
      console.error("Create ride error:", error);
      toast.error(error.response?.data?.message || "Failed to create ride. Please check input values.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-vh-100 d-flex flex-column" style={{ background: "var(--dark-gradient)" }}>
      <Navbar />

      <div className="container my-5 animated-fade-in">
        <div className="row justify-content-center">
          <div className="col-lg-8">
            <div className="glass-panel p-4 p-md-5">
              <div className="d-flex justify-content-between align-items-center mb-4 pb-3 border-bottom border-secondary border-opacity-10">
                <div>
                  <h3 className="fw-bold mb-1" style={{ color: "var(--text-primary)" }}>🚗 Offer a Ride</h3>
                  <p className="text-muted mb-0 small">Share trip details to match with passengers</p>
                </div>
                <button className="btn btn-secondary py-2" onClick={() => navigate("/dashboard")}>
                  ← Back
                </button>
              </div>

              <form onSubmit={createRide}>
                <div className="row g-3 mb-4">
                  <div className="col-md-6">
                    <label className="text-muted small mb-2 fw-medium">Leaving From</label>
                    <input
                      className="form-control"
                      placeholder="e.g. Gurgaon Hub"
                      value={source}
                      onChange={(e) => setSource(e.target.value)}
                      required
                    />
                  </div>
                  <div className="col-md-6">
                    <label className="text-muted small mb-2 fw-medium">Going To</label>
                    <input
                      className="form-control"
                      placeholder="e.g. Noida Cyber City"
                      value={destination}
                      onChange={(e) => setDestination(e.target.value)}
                      required
                    />
                  </div>

                  <div className="col-md-6">
                    <label className="text-muted small mb-2 fw-medium">Departure Date</label>
                    <input
                      type="date"
                      className="form-control"
                      value={departureDate}
                      onChange={(e) => setDepartureDate(e.target.value)}
                      required
                    />
                  </div>
                  <div className="col-md-6">
                    <label className="text-muted small mb-2 fw-medium">Departure Time</label>
                    <input
                      type="time"
                      className="form-control"
                      value={departureTime}
                      onChange={(e) => setDepartureTime(e.target.value)}
                      required
                    />
                  </div>

                  <div className="col-md-6">
                    <label className="text-muted small mb-2 fw-medium">Available Seats (1–8)</label>
                    <input
                      type="number"
                      className="form-control"
                      placeholder="e.g. 4"
                      min="1"
                      max="8"
                      value={availableSeats}
                      onChange={(e) => setAvailableSeats(e.target.value)}
                      required
                    />
                  </div>
                  <div className="col-md-6">
                    <label className="text-muted small mb-2 fw-medium">Price Per Seat (₹)</label>
                    <input
                      type="number"
                      step="0.01"
                      className="form-control"
                      placeholder="e.g. 150.00"
                      min="0"
                      value={pricePerSeat}
                      onChange={(e) => setPricePerSeat(e.target.value)}
                      required
                    />
                  </div>

                  <div className="col-12">
                    <label className="text-muted small mb-2 fw-medium">Vehicle Details</label>
                    <input
                      className="form-control"
                      placeholder="e.g. Honda City (Black)"
                      value={vehicleName}
                      onChange={(e) => setVehicleName(e.target.value)}
                      required
                    />
                  </div>
                </div>

                <button type="submit" className="btn btn-success w-100 py-3 fw-bold" disabled={loading}>
                  {loading ? <span className="spinner-border spinner-border-sm me-2"></span> : null}
                  Publish Ride Offer
                </button>
              </form>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default CreateRidePage;
