import { useEffect, useState } from "react";
import Navbar from "../components/Navbar";
import api from "../services/api";
import { toast } from "react-toastify";

function ReviewsPage() {
  const [reviews, setReviews] = useState([]);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [eligibleRides, setEligibleRides] = useState([]);

  const [selectedRideId, setSelectedRideId] = useState("");
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState("");

  useEffect(() => {
    const fetchData = async () => {
      setLoading(true);
      try {
        const [reviewsRes, bookingsRes] = await Promise.all([
          api.get("/reviews", { params: { page: 0, size: 50 } }),
          api.get("/bookings", { params: { page: 0, size: 50 } }),
        ]);

        const reviewItems = Array.isArray(reviewsRes.data?.content) ? reviewsRes.data.content : [];
        setReviews(reviewItems);

        const currentUserId = Number(localStorage.getItem("userId"));
        const reviewedRideIds = new Set(
          reviewItems
            .filter((r) => currentUserId && r.reviewerId === currentUserId && r.rideId != null)
            .map((r) => r.rideId)
        );

        const bookingItems = Array.isArray(bookingsRes.data?.content) ? bookingsRes.data.content : [];
        const completed = bookingItems.filter(
          (b) => b.bookingStatus === "COMPLETED" && !reviewedRideIds.has(b.rideId)
        );
        const uniqueRides = [
          ...new Map(
            completed.map((b) => [
              b.rideId,
              {
                rideId: b.rideId,
                driverId: b.driverId,
                driverName: b.driverName,
                route: `${b.source} → ${b.destination}`,
              },
            ])
          ).values(),
        ];
        setEligibleRides(uniqueRides);
        if (uniqueRides.length > 0) {
          setSelectedRideId(String(uniqueRides[0].rideId));
        }
      } catch (error) {
        console.error("Failed to load data:", error);
        toast.error("Failed to load reviews.");
      } finally {
        setLoading(false);
      }
    };
    fetchData();
  }, []);

  const createReview = async (e) => {
    e.preventDefault();
    const targetRide = eligibleRides.find((r) => String(r.rideId) === selectedRideId);

    if (!targetRide || !comment.trim()) {
      toast.warning("Please select a completed ride and write your comment.");
      return;
    }

    setSubmitting(true);
    try {
      const response = await api.post("/reviews", {
        revieweeId: targetRide.driverId,
        rideId: targetRide.rideId,
        rating: parseInt(rating, 10),
        comment: comment.trim(),
      });

      toast.success("Review published successfully!");
      setReviews((prev) => [response.data, ...prev]);
      const remaining = eligibleRides.filter((r) => r.rideId !== targetRide.rideId);
      setEligibleRides(remaining);
      setSelectedRideId(remaining.length > 0 ? String(remaining[0].rideId) : "");
      setComment("");
      setRating(5);
    } catch (error) {
      console.error("Create review error:", error);
      toast.error(
        error.response?.data?.message ||
          "Failed to submit review. Only completed rides can be reviewed once."
      );
    } finally {
      setSubmitting(false);
    }
  };

  const hasEligibleRides = eligibleRides.length > 0;

  return (
    <div className="min-vh-100 d-flex flex-column" style={{ background: "var(--bg-base)" }}>
      <Navbar />

      <div className="page-header">
        <div className="container">
          <h2>Feedback &amp; Reviews</h2>
          <p>Read experiences shared by our community or write your own verified review.</p>
        </div>
      </div>

      <div className="container my-5 animated-fade-in flex-grow-1">
        <div className="row g-4">
          <div className="col-lg-5">
            <div className="glass-panel p-4 position-sticky" style={{ top: "90px" }}>
              <h5 className="fw-bold mb-1" style={{ color: "var(--text-primary)" }}>Write a Review</h5>

              {hasEligibleRides ? (
                <div
                  className="p-3 rounded-3 mb-4"
                  style={{
                    background: "#dcfce7",
                    border: "1px solid #bbf7d0",
                    fontSize: "13px",
                    color: "#166534",
                  }}
                >
                  You can review <strong>{eligibleRides.length}</strong> completed ride{eligibleRides.length > 1 ? "s" : ""} (one review per ride).
                </div>
              ) : (
                <div
                  className="p-3 rounded-3 mb-4"
                  style={{
                    background: "#fef9c3",
                    border: "1px solid #fde68a",
                    fontSize: "13px",
                    color: "#854d0e",
                  }}
                >
                  You can only review a driver after your booking is marked <strong>completed</strong> (one review per ride).
                </div>
              )}

              <form onSubmit={createReview}>
                <div className="mb-3">
                  <label className="form-label small fw-medium">Select Completed Ride to Review</label>
                  {hasEligibleRides ? (
                    <select
                      id="rideId"
                      className="form-select"
                      value={selectedRideId}
                      onChange={(e) => setSelectedRideId(e.target.value)}
                      required
                    >
                      {eligibleRides.map((item) => (
                        <option key={item.rideId} value={item.rideId}>
                          {item.driverName} — {item.route}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <input className="form-control" value="No completed rides left to review" disabled />
                  )}
                </div>

                <div className="mb-3">
                  <label className="form-label small fw-medium">Rating Score</label>
                  <div className="star-rating">
                    {[5, 4, 3, 2, 1].map((star) => (
                      <span key={star}>
                        <input
                          type="radio"
                          id={`star-${star}`}
                          name="rating"
                          value={star}
                          checked={rating === star}
                          onChange={() => setRating(star)}
                          disabled={!hasEligibleRides}
                        />
                        <label
                          htmlFor={`star-${star}`}
                          style={{
                            color: rating >= star ? "#f59e0b" : "#d1d5db",
                            opacity: hasEligibleRides ? 1 : 0.4,
                          }}
                        >
                          &#9733;
                        </label>
                      </span>
                    ))}
                  </div>
                </div>

                <div className="mb-4">
                  <label className="form-label small fw-medium">Your Experience</label>
                  <textarea
                    id="reviewComment"
                    className="form-control"
                    rows="4"
                    placeholder={
                      hasEligibleRides
                        ? "Share details of your journey experience..."
                        : "You need a completed booking to write a review."
                    }
                    value={comment}
                    onChange={(e) => setComment(e.target.value)}
                    required
                    disabled={!hasEligibleRides}
                  ></textarea>
                </div>

                <button
                  type="submit"
                  className="btn btn-primary w-100 py-3 fw-semibold"
                  disabled={submitting || !hasEligibleRides}
                >
                  {submitting ? (
                    <>
                      <span className="spinner-border spinner-border-sm me-2" />
                      Submitting...
                    </>
                  ) : (
                    "Submit Review"
                  )}
                </button>
              </form>
            </div>
          </div>

          <div className="col-lg-7">
            <h5 className="fw-bold mb-4" style={{ color: "var(--text-primary)" }}>
              Community Reviews
              <span
                className="ms-2 badge rounded-pill"
                style={{
                  background: "#e0f2fe",
                  color: "#0369a1",
                  border: "1px solid #bae6fd",
                  fontSize: "12px",
                }}
              >
                {reviews.length}
              </span>
            </h5>

            {loading ? (
              <div className="text-center py-5">
                <div className="spinner-border" style={{ color: "var(--accent)" }} role="status" />
                <p className="mt-3" style={{ color: "var(--text-muted-color)" }}>Loading reviews...</p>
              </div>
            ) : reviews.length === 0 ? (
              <div className="glass-panel p-5 text-center">
                <div style={{ fontSize: "48px", marginBottom: "12px" }}>&#128172;</div>
                <h5 className="fw-bold mb-2" style={{ color: "var(--text-primary)" }}>No Reviews Yet</h5>
                <p style={{ color: "var(--text-muted-color)" }}>Be the first to share your carpooling experience!</p>
              </div>
            ) : (
              <div className="d-flex flex-column gap-3">
                {reviews.map((review) => (
                  <div key={review.id} className="glass-panel p-4 animated-fade-in">
                    <div className="d-flex justify-content-between align-items-start mb-2">
                      <div>
                        <span className="fw-semibold" style={{ color: "var(--text-primary)", fontSize: "15px" }}>
                          {review.revieweeName}
                        </span>
                        <span
                          className="ms-2 badge rounded-pill"
                          style={{
                            background: "#f1f5f9",
                            color: "#64748b",
                            border: "1px solid #e2e8f0",
                            fontSize: "11px",
                          }}
                        >
                          Driver
                        </span>
                      </div>
                      <div style={{ color: "#f59e0b", fontSize: "18px", letterSpacing: "2px" }}>
                        {"\u2605".repeat(review.rating)}
                        <span style={{ color: "#d1d5db" }}>{"\u2605".repeat(5 - review.rating)}</span>
                      </div>
                    </div>

                    <p className="mb-3" style={{ color: "var(--text-secondary)", fontSize: "14px", lineHeight: "1.6" }}>
                      &quot;{review.comment}&quot;
                    </p>

                    <div className="d-flex justify-content-between align-items-center" style={{ fontSize: "12px", color: "var(--text-dim)" }}>
                      <span><strong style={{ color: "var(--text-muted-color)" }}>{review.reviewerName}</strong></span>
                      <span
                        className="badge rounded-pill"
                        style={{
                          background: "#d1fae5",
                          color: "#065f46",
                          border: "1px solid #a7f3d0",
                          fontSize: "10px",
                        }}
                      >
                        Verified Commuter
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>

      <footer className="text-center py-4 small" style={{ borderTop: "1px solid var(--border)", color: "var(--text-dim)" }}>
        RideShare &copy; 2026.
      </footer>
    </div>
  );
}

export default ReviewsPage;
