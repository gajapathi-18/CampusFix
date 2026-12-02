import { useEffect, useState } from "react";
import API from "../api/axiosConfig";

function ComplaintAttachments({ complaintId, attachmentCount }) {
    const [attachments, setAttachments] = useState([]);
    const [error, setError] = useState("");

    useEffect(() => {
        if (!attachmentCount) {
            return undefined;
        }

        let cancelled = false;
        API.get(`/complaints/${complaintId}/attachments`)
            .then((response) => {
                if (!cancelled) {
                    setAttachments(
                        Array.isArray(response.data) ? response.data : []
                    );
                    setError("");
                }
            })
            .catch((requestError) => {
                console.error(
                    "Complaint photo loading error:",
                    requestError.response?.data || requestError
                );
                if (!cancelled) {
                    setError("Unable to load attached photos.");
                }
            });

        return () => {
            cancelled = true;
        };
    }, [complaintId, attachmentCount]);

    if (!attachmentCount) return null;

    const apiBase = (API.defaults.baseURL || "/api").replace(/\/$/, "");

    return (
        <div className="complaint-attachments">
            <h4>Attached photos ({attachmentCount})</h4>
            {error && <p role="status">{error}</p>}
            <div className="complaint-attachment-grid">
                {attachments.map((attachment) => {
                    const url = `${apiBase}/complaints/${complaintId}/attachments/${attachment.id}`;
                    return (
                        <a
                            key={attachment.id}
                            href={url}
                            target="_blank"
                            rel="noreferrer"
                            aria-label={`Open photo ${attachment.fileName}`}
                        >
                            <img
                                src={url}
                                alt={`Evidence for complaint #${complaintId}`}
                                loading="lazy"
                            />
                        </a>
                    );
                })}
            </div>
        </div>
    );
}

export default ComplaintAttachments;
