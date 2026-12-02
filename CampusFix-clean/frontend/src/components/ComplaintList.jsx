import { useCallback, useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import API from "../api/axiosConfig";
import ComplaintAttachments from "./ComplaintAttachments";
import ComplaintDiscussion from "./ComplaintDiscussion";
import ComplaintSla from "./ComplaintSla";
import ComplaintTimeline from "./ComplaintTimeline";

function ComplaintList({ userId, refreshKey }) {
    const [complaints, setComplaints] = useState([]);
    const [feedbackByComplaint, setFeedbackByComplaint] = useState({});
    const [feedbackDrafts, setFeedbackDrafts] = useState({});
    const [reopenDrafts, setReopenDrafts] = useState({});
    const [submittingFeedbackId, setSubmittingFeedbackId] = useState(null);
    const [reopeningId, setReopeningId] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const fetchComplaints = useCallback(async () => {
        try {
            const [complaintsResponse, feedbackResponse] = await Promise.all([
                API.get(`/complaints/user/${userId}`),
                API.get(`/feedback/user/${userId}`)
            ]);
            const complaintData = Array.isArray(complaintsResponse.data)
                ? complaintsResponse.data
                : [];
            const feedbackData = Array.isArray(feedbackResponse.data)
                ? feedbackResponse.data
                : [];
            setComplaints(complaintData);
            setFeedbackByComplaint(Object.fromEntries(
                feedbackData.map((feedback) => [feedback.complaintId, feedback])
            ));
            setError("");
        } catch (err) {
            console.error("Complaint loading error:", err.response?.data || err);
            setError("Unable to load your complaints.");
        } finally {
            setLoading(false);
        }
    }, [userId]);

    const submitFeedback = async (event, complaintId) => {
        event.preventDefault();
        const draft = feedbackDrafts[complaintId] || { rating: "5", comment: "" };

        try {
            setSubmittingFeedbackId(complaintId);
            setError("");
            const response = await API.post(`/feedback/${complaintId}`, {
                rating: Number(draft.rating),
                comment: draft.comment
            });
            setFeedbackByComplaint((previous) => ({
                ...previous,
                [complaintId]: response.data
            }));
        } catch (err) {
            console.error("Feedback submission error:", err.response?.data || err);
            setError(
                err.response?.data?.message ||
                "Unable to submit feedback."
            );
        } finally {
            setSubmittingFeedbackId(null);
        }
    };

    const reopenComplaint = async (event, complaintId) => {
        event.preventDefault();
        try {
            setReopeningId(complaintId);
            setError("");
            await API.post(`/complaints/${complaintId}/reopen`, {
                remarks: reopenDrafts[complaintId] || ""
            });
            setReopenDrafts((previous) => ({
                ...previous,
                [complaintId]: ""
            }));
            setLoading(true);
            await fetchComplaints();
        } catch (err) {
            console.error("Complaint reopen error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to reopen complaint.");
        } finally {
            setReopeningId(null);
        }
    };

    useEffect(() => {
        const timer = setTimeout(fetchComplaints, 0);
        return () => clearTimeout(timer);
    }, [fetchComplaints, refreshKey]);

    const refreshComplaints = () => {
        setLoading(true);
        fetchComplaints();
    };

    const getStatusClass = (status) => {
        return `status-badge status-${(status || "submitted").toLowerCase()}`;
    };

    if (loading) return <div className="student-card">Loading complaints...</div>;

    return (
        <div className="student-card">
            <div className="complaint-list-heading">
                <div>
                    <h2>My Complaints</h2>
                    <p className="student-muted">
                        Track the progress of your reported issues.
                    </p>
                </div>

                <button
                    type="button"
                    className="refresh-btn"
                    onClick={refreshComplaints}
                    title="Refresh complaints"
                >
                    <RefreshCw size={18} />
                </button>
            </div>

            {error && <div className="student-error" role="alert">{error}</div>}

            {!error && complaints.length === 0 && (
                <div className="empty-state">
                    <h3>No complaints yet</h3>
                    <p>Your submitted complaints will appear here.</p>
                </div>
            )}

            <div className="complaint-items">
                {complaints.map((complaint) => (
                    <div className="complaint-item" key={complaint.id}>
                        <div className="complaint-item-top">
                            <div>
                                <h3>{complaint.title}</h3>
                                <span className="complaint-id">
                                    Complaint #{complaint.id}
                                </span>
                            </div>

                            <span className={getStatusClass(complaint.status)}>
                                {(complaint.status || "SUBMITTED").replace("_", " ")}
                            </span>
                        </div>

                        <p className="complaint-description">
                            {complaint.description}
                        </p>

                        <ComplaintAttachments
                            complaintId={complaint.id}
                            attachmentCount={complaint.attachmentCount}
                        />
                        <ComplaintDiscussion complaintId={complaint.id} />

                        <div className="complaint-meta">
                            <span>Category: {complaint.category}</span>
                            <span>Location: {complaint.location}</span>
                            <span>Priority: {complaint.priority}</span>
                            <span>Department: {complaint.departmentName || "Pending Review"}</span>
                            <span>Assigned Staff: {complaint.assignedStaffName || "Pending"}</span>
                            {complaint.supportCount > 0 && (
                                <span>Community support: {complaint.supportCount}</span>
                            )}
                        </div>

                        <ComplaintSla complaint={complaint} />

                        <p className="complaint-date">
                            Submitted: {complaint.createdAt
                                ? new Date(complaint.createdAt).toLocaleString()
                                : "Date unavailable"}
                        </p>

                        <ComplaintTimeline complaintId={complaint.id} />

                        {["RESOLVED", "CLOSED"].includes(complaint.status) && (
                            <div className="complaint-reopen">
                                <h4>Still an issue?</h4>
                                {complaint.reopenAvailable ? (
                                        <>
                                            <p>
                                                Reopen this report before{" "}
                                                {new Date(complaint.reopenUntil).toLocaleString()}.
                                            </p>
                                            <form onSubmit={(event) => reopenComplaint(event, complaint.id)}>
                                                <label htmlFor={`reopen-${complaint.id}`}>
                                                    What still needs attention? (optional)
                                                </label>
                                                <textarea
                                                    id={`reopen-${complaint.id}`}
                                                    maxLength="400"
                                                    value={reopenDrafts[complaint.id] || ""}
                                                    onChange={(event) => setReopenDrafts((previous) => ({
                                                        ...previous,
                                                        [complaint.id]: event.target.value
                                                    }))}
                                                />
                                                <button
                                                    type="submit"
                                                    disabled={reopeningId === complaint.id}
                                                >
                                                    {reopeningId === complaint.id
                                                        ? "Reopening…"
                                                        : "Reopen complaint"}
                                                </button>
                                            </form>
                                        </>
                                    ) : (
                                        <p>The seven-day reopen window has expired.</p>
                                    )}
                            </div>
                        )}

                        {complaint.status === "RESOLVED" && (
                            <div className="complaint-feedback">
                                <h4>Your feedback</h4>
                                {feedbackByComplaint[complaint.id] ? (
                                    <p>
                                        Rated {feedbackByComplaint[complaint.id].rating}/5
                                        {feedbackByComplaint[complaint.id].comment
                                            ? ` — ${feedbackByComplaint[complaint.id].comment}`
                                            : ""}
                                    </p>
                                ) : (
                                    <form onSubmit={(event) => submitFeedback(event, complaint.id)}>
                                        <label htmlFor={`rating-${complaint.id}`}>Rating</label>
                                        <select
                                            id={`rating-${complaint.id}`}
                                            value={feedbackDrafts[complaint.id]?.rating || "5"}
                                            onChange={(event) => setFeedbackDrafts((previous) => ({
                                                ...previous,
                                                [complaint.id]: {
                                                    ...previous[complaint.id],
                                                    rating: event.target.value
                                                }
                                            }))}
                                        >
                                            {[5, 4, 3, 2, 1].map((rating) => (
                                                <option key={rating} value={rating}>{rating} / 5</option>
                                            ))}
                                        </select>
                                        <label htmlFor={`feedback-${complaint.id}`}>Comment (optional)</label>
                                        <textarea
                                            id={`feedback-${complaint.id}`}
                                            maxLength="1000"
                                            value={feedbackDrafts[complaint.id]?.comment || ""}
                                            onChange={(event) => setFeedbackDrafts((previous) => ({
                                                ...previous,
                                                [complaint.id]: {
                                                    ...previous[complaint.id],
                                                    comment: event.target.value
                                                }
                                            }))}
                                        />
                                        <button
                                            type="submit"
                                            disabled={submittingFeedbackId === complaint.id}
                                        >
                                            {submittingFeedbackId === complaint.id
                                                ? "Submitting..."
                                                : "Submit feedback"}
                                        </button>
                                    </form>
                                )}
                            </div>
                        )}
                    </div>
                ))}
            </div>
        </div>
    );
}

export default ComplaintList;
