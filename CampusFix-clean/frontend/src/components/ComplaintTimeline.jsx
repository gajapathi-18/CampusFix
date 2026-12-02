import { useState } from "react";
import API from "../api/axiosConfig";

function ComplaintTimeline({ complaintId }) {
    const [expanded, setExpanded] = useState(false);
    const [history, setHistory] = useState([]);
    const [loaded, setLoaded] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const toggleTimeline = async () => {
        if (expanded) {
            setExpanded(false);
            return;
        }

        setExpanded(true);
        if (loaded) {
            return;
        }

        try {
            setLoading(true);
            setError("");
            const response = await API.get(`/complaints/${complaintId}/history`);
            setHistory(Array.isArray(response.data) ? response.data : []);
            setLoaded(true);
        } catch (requestError) {
            console.error("Complaint timeline error:", requestError.response?.data || requestError);
            setError(
                requestError.response?.data?.message
                    || "Unable to load the complaint timeline."
            );
        } finally {
            setLoading(false);
        }
    };

    return (
        <section className="complaint-timeline">
            <button
                type="button"
                className="complaint-timeline-toggle"
                aria-expanded={expanded}
                onClick={toggleTimeline}
            >
                {expanded ? "Hide progress timeline" : "View progress timeline"}
            </button>
            {expanded && (
                <div className="complaint-timeline-content">
                    {loading && <p role="status">Loading timeline…</p>}
                    {error && <p className="student-error" role="alert">{error}</p>}
                    {!loading && !error && history.length === 0 && (
                        <p>No status updates have been recorded yet.</p>
                    )}
                    {!loading && !error && history.length > 0 && (
                        <ol>
                            {history.map((entry) => (
                                <li key={entry.id}>
                                    <strong>
                                        {entry.oldStatus === entry.newStatus
                                            ? entry.newStatus.replace(/_/g, " ")
                                            : `${entry.oldStatus.replace(/_/g, " ")} → ${entry.newStatus.replace(/_/g, " ")}`}
                                    </strong>
                                    {entry.remarks && <span>{entry.remarks}</span>}
                                    <small>
                                        {entry.changedByName ? `${entry.changedByName} · ` : ""}
                                        {new Date(entry.changedAt).toLocaleString()}
                                    </small>
                                </li>
                            ))}
                        </ol>
                    )}
                </div>
            )}
        </section>
    );
}

export default ComplaintTimeline;
