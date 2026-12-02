import { useState } from "react";
import { MapPin, CalendarDays, User, MessageSquare } from "lucide-react";
import API from "../api/axiosConfig";
import ComplaintAttachments from "./ComplaintAttachments";
import ComplaintDiscussion from "./ComplaintDiscussion";
import ComplaintSla from "./ComplaintSla";
import ComplaintTimeline from "./ComplaintTimeline";

function MaintenanceTaskList({ tasks, onRefresh }) {
    const [updatingId, setUpdatingId] = useState(null);
    const [error, setError] = useState("");
    const [remarksByTask, setRemarksByTask] = useState({});

    const handleRemarkChange = (id, value) => {
        setRemarksByTask((prev) => ({
            ...prev,
            [id]: value
        }));
    };

    const updateStatus = async (complaintId, status) => {
        try {
            setUpdatingId(complaintId);
            setError("");

            const remarks = remarksByTask[complaintId] || "";

            await API.patch(`/complaints/${complaintId}/status`, {
                status,
                remarks: remarks.trim() ? remarks.trim() : undefined
            });

            setRemarksByTask((prev) => {
                const updated = { ...prev };
                delete updated[complaintId];
                return updated;
            });

            await onRefresh();
        } catch (err) {
            console.error("Status update error:", err.response?.data || err);
            setError(
                err.response?.data?.message ||
                "Could not update status. Check the backend response."
            );
        } finally {
            setUpdatingId(null);
        }
    };

    if (!tasks || tasks.length === 0) {
        return (
            <div className="maintenance-empty">
                <h3>No assigned tasks</h3>
                <p>Complaints assigned to you by an Admin will appear here.</p>
            </div>
        );
    }

    return (
        <div className="maintenance-task-list">
            {error && <div className="maintenance-error">{error}</div>}
            {tasks.map((complaint, index) => {
                const id = complaint.id || complaint.complaintId || index;
                const status = complaint.status || "ASSIGNED";
                const terminal = ["RESOLVED", "REJECTED", "CLOSED"].includes(status);

                return (
                    <article className="maintenance-task" key={id}>
                        <div className="maintenance-task-heading">
                            <div>
                                <span className="maintenance-task-id">
                                    COMPLAINT #{id}
                                </span>
                                <h3>{complaint.title || "Campus issue"}</h3>
                            </div>

                            <span className={`maintenance-status status-${status.toLowerCase()}`}>
                                {status.replace("_", " ")}
                            </span>
                        </div>

                        <p className="maintenance-description">
                            {complaint.description || "No description provided."}
                        </p>

                        <ComplaintAttachments
                            complaintId={id}
                            attachmentCount={complaint.attachmentCount}
                        />
                        <ComplaintDiscussion complaintId={id} />

                        <div className="maintenance-task-meta">
                            <span>
                                <MapPin size={15} />
                                {complaint.location || "Location unavailable"}
                            </span>
                            <span>Category: {complaint.category || "N/A"}</span>
                            <span>Priority: {complaint.priority || "N/A"}</span>
                            <span>Department: {complaint.departmentName || "N/A"}</span>
                            {complaint.userName && (
                                <span>
                                    <User size={15} /> Submitter: {complaint.userName}
                                </span>
                            )}
                        </div>

                        <ComplaintSla complaint={complaint} />
                        <ComplaintTimeline complaintId={id} />

                        {!terminal && (
                            <div style={{ marginTop: "12px", marginBottom: "8px" }}>
                                <label style={{ display: "flex", alignItems: "center", gap: "6px", fontSize: "12px", fontWeight: "600", color: "#475569", marginBottom: "4px" }}>
                                    <MessageSquare size={14} /> Resolution Notes / Progress Remarks (optional):
                                </label>
                                <input
                                    type="text"
                                    value={remarksByTask[id] || ""}
                                    onChange={(e) => handleRemarkChange(id, e.target.value)}
                                    placeholder={status === "ASSIGNED" ? "e.g. Inspecting the site..." : "e.g. Replaced capacitor, checked wiring, working fine."}
                                    style={{
                                        width: "100%",
                                        padding: "8px 12px",
                                        borderRadius: "6px",
                                        border: "1px solid #cbd5e1",
                                        fontSize: "13px"
                                    }}
                                />
                            </div>
                        )}

                        <div className="maintenance-task-footer">
                            <span>
                                <CalendarDays size={15} />
                                {complaint.createdAt
                                    ? new Date(complaint.createdAt).toLocaleDateString()
                                    : "Date unavailable"}
                            </span>

                            {!terminal && (
                                <div className="maintenance-task-actions">
                                    {status === "ASSIGNED" && (
                                        <button
                                            disabled={updatingId === id}
                                            onClick={() => updateStatus(id, "IN_PROGRESS")}
                                        >
                                            {updatingId === id ? "Updating..." : "Start Work"}
                                        </button>
                                    )}

                                    {status === "IN_PROGRESS" && (
                                        <button
                                            disabled={updatingId === id}
                                            onClick={() => updateStatus(id, "RESOLVED")}
                                        >
                                            {updatingId === id ? "Updating..." : "Mark Resolved"}
                                        </button>
                                    )}
                                </div>
                            )}
                        </div>
                    </article>
                );
            })}
        </div>
    );
}

export default MaintenanceTaskList;
