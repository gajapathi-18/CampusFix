import { useEffect, useState } from "react";
import API from "../api/axiosConfig";

function AdminFeedbackList() {
    const [feedback, setFeedback] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        let cancelled = false;
        API.get("/feedback")
            .then((response) => {
                if (!cancelled) {
                    setFeedback(Array.isArray(response.data) ? response.data : []);
                }
            })
            .catch((err) => {
                console.error("Feedback loading error:", err.response?.data || err);
                if (!cancelled) setError("Unable to load feedback.");
            })
            .finally(() => {
                if (!cancelled) setLoading(false);
            });

        return () => {
            cancelled = true;
        };
    }, []);

    return (
        <section className="admin-panel">
            <div className="admin-panel-heading">
                <div>
                    <h2>Student & Staff Feedback</h2>
                    <p>Ratings and comments submitted after complaint resolution.</p>
                </div>
            </div>

            {loading && <p>Loading feedback...</p>}
            {error && <div className="admin-error">{error}</div>}
            {!loading && !error && feedback.length === 0 && (
                <div className="admin-empty">No feedback has been submitted.</div>
            )}
            {!loading && feedback.map((item) => (
                <article className="admin-feedback-item" key={item.id}>
                    <div>
                        <strong>{item.studentName || "Campus user"}</strong>
                        <span>Complaint #{item.complaintId}</span>
                    </div>
                    <strong>{item.rating}/5</strong>
                    {item.comment && <p>{item.comment}</p>}
                    <small>
                        {item.createdAt
                            ? new Date(item.createdAt).toLocaleString()
                            : "Date unavailable"}
                    </small>
                </article>
            ))}
        </section>
    );
}

export default AdminFeedbackList;
