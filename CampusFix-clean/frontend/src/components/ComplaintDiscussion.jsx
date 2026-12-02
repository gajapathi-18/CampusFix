import { useCallback, useState } from "react";
import { MessageSquare, Send } from "lucide-react";
import API from "../api/axiosConfig";

function ComplaintDiscussion({ complaintId }) {
    const [expanded, setExpanded] = useState(false);
    const [comments, setComments] = useState([]);
    const [draft, setDraft] = useState("");
    const [hasLoaded, setHasLoaded] = useState(false);
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState("");

    const loadComments = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            const response = await API.get(`/complaints/${complaintId}/comments`);
            setComments(Array.isArray(response.data) ? response.data : []);
            setHasLoaded(true);
        } catch (err) {
            console.error("Complaint discussion loading error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to load this discussion.");
        } finally {
            setLoading(false);
        }
    }, [complaintId]);

    const toggleDiscussion = () => {
        const shouldExpand = !expanded;
        setExpanded(shouldExpand);
        if (shouldExpand && !hasLoaded) {
            loadComments();
        }
    };

    const submitComment = async (event) => {
        event.preventDefault();
        const content = draft.trim();
        if (!content) return;

        setSubmitting(true);
        setError("");
        try {
            const response = await API.post(
                `/complaints/${complaintId}/comments`,
                { content }
            );
            setComments((previous) => [...previous, response.data]);
            setDraft("");
        } catch (err) {
            console.error("Complaint discussion submission error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to send your message.");
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <section className="complaint-discussion">
            <button
                type="button"
                className="discussion-toggle"
                onClick={toggleDiscussion}
                aria-expanded={expanded}
                aria-controls={`discussion-${complaintId}`}
            >
                <MessageSquare size={16} />
                {expanded ? "Hide discussion" : "Open discussion"}
            </button>

            {expanded && (
                <div className="discussion-panel" id={`discussion-${complaintId}`}>
                    <div className="discussion-heading">
                        <h4>Complaint discussion</h4>
                        <button
                            type="button"
                            onClick={loadComments}
                            disabled={loading}
                        >
                            {loading ? "Refreshing..." : "Refresh"}
                        </button>
                    </div>

                    {error && <p className="discussion-error" role="alert">{error}</p>}
                    {loading && !hasLoaded && <p>Loading messages...</p>}
                    {!loading && hasLoaded && comments.length === 0 && (
                        <p className="discussion-empty">
                            No messages yet. Send a message to follow up on this complaint.
                        </p>
                    )}

                    {comments.length > 0 && (
                        <ol className="discussion-messages">
                            {comments.map((comment) => (
                                <li className="discussion-message" key={comment.id}>
                                    <div className="discussion-message-meta">
                                        <strong>{comment.authorName}</strong>
                                        <span>{(comment.authorRole || "").replace("_", " ")}</span>
                                        <time dateTime={comment.createdAt}>
                                            {comment.createdAt
                                                ? new Date(comment.createdAt).toLocaleString()
                                                : "Time unavailable"}
                                        </time>
                                    </div>
                                    <p>{comment.content}</p>
                                </li>
                            ))}
                        </ol>
                    )}

                    <form className="discussion-form" onSubmit={submitComment}>
                        <label htmlFor={`discussion-input-${complaintId}`}>
                            Add a message
                        </label>
                        <textarea
                            id={`discussion-input-${complaintId}`}
                            value={draft}
                            onChange={(event) => setDraft(event.target.value)}
                            maxLength={2000}
                            rows={3}
                            required
                            placeholder="Share an update or ask a follow-up question..."
                        />
                        <div className="discussion-form-footer">
                            <span>{draft.length}/2000</span>
                            <button
                                type="submit"
                                disabled={submitting || !draft.trim()}
                            >
                                <Send size={15} />
                                {submitting ? "Sending..." : "Send message"}
                            </button>
                        </div>
                    </form>
                </div>
            )}
        </section>
    );
}

export default ComplaintDiscussion;
