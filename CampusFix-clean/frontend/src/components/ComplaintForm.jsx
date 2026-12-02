import { useEffect, useRef, useState } from "react";
import API from "../api/axiosConfig";

const MAX_ATTACHMENTS = 3;
const MAX_ATTACHMENT_SIZE = 5 * 1024 * 1024;

function composeLocation({ building, floor, room, details }) {
    return [
        building.trim() ? `Building ${building.trim()}` : "",
        floor.trim() ? `Floor ${floor.trim()}` : "",
        room.trim() ? `Room ${room.trim()}` : "",
        details.trim()
    ].filter(Boolean).join(", ");
}

function ComplaintForm({ onSuccess }) {
    const [form, setForm] = useState({
        title: "",
        description: "",
        category: "Technical",
        building: "",
        floor: "",
        room: "",
        location: "",
        priority: "MEDIUM"
    });

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [successMessage, setSuccessMessage] = useState("");
    const [attachments, setAttachments] = useState([]);
    const [similarState, setSimilarState] = useState({
        key: "",
        reports: [],
        loading: false,
        error: ""
    });
    const [supportingId, setSupportingId] = useState(null);
    const attachmentInputRef = useRef(null);
    const similarLocation = composeLocation({
        building: form.building,
        floor: form.floor,
        room: form.room,
        details: form.location
    });
    const similarQueryKey = JSON.stringify([
        form.category.trim().toLowerCase(),
        similarLocation.toLowerCase()
    ]);
    const similarStateIsCurrent = similarState.key === similarQueryKey;
    const similarReports = similarStateIsCurrent ? similarState.reports : [];
    const similarLoading = similarStateIsCurrent && similarState.loading;
    const similarError = similarStateIsCurrent ? similarState.error : "";

    useEffect(() => {
        if (!form.category.trim() || !similarLocation) return undefined;

        let active = true;
        const timer = setTimeout(async () => {
            setSimilarState({
                key: similarQueryKey,
                reports: [],
                loading: true,
                error: ""
            });
            try {
                const response = await API.get("/complaints/similar", {
                    params: { category: form.category, location: similarLocation }
                });
                if (active) {
                    setSimilarState({
                        key: similarQueryKey,
                        reports: Array.isArray(response.data) ? response.data : [],
                        loading: false,
                        error: ""
                    });
                }
            } catch (err) {
                console.error("Similar complaint lookup error:", err.response?.data || err);
                if (active) {
                    setSimilarState({
                        key: similarQueryKey,
                        reports: [],
                        loading: false,
                        error: "Unable to check for similar open reports."
                    });
                }
            }
        }, 350);

        return () => {
            active = false;
            clearTimeout(timer);
        };
    }, [
        form.category,
        form.building,
        form.floor,
        form.room,
        form.location,
        similarLocation,
        similarQueryKey
    ]);

    const handleChange = (e) => {
        setForm({
            ...form,
            [e.target.name]: e.target.value
        });
    };

    const handleAttachmentChange = (event) => {
        const files = Array.from(event.target.files || []);
        if (files.length > MAX_ATTACHMENTS) {
            setAttachments([]);
            setError(`Choose no more than ${MAX_ATTACHMENTS} photos.`);
            event.target.value = "";
            return;
        }
        if (files.some((file) => file.size > MAX_ATTACHMENT_SIZE)) {
            setAttachments([]);
            setError("Each photo must be 5 MB or smaller.");
            event.target.value = "";
            return;
        }

        setError("");
        setAttachments(files);
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        const location = composeLocation({
            building: form.building,
            floor: form.floor,
            room: form.room,
            details: form.location
        });
        if (!location) {
            setError("Enter a building, floor, room, or other location detail.");
            return;
        }

        setLoading(true);
        setError("");
        setSuccessMessage("");

        try {
            const complaint = { ...form, location };
            let response;
            if (attachments.length > 0) {
                const body = new FormData();
                body.append(
                    "complaint",
                    new Blob([JSON.stringify(complaint)], {
                        type: "application/json"
                    })
                );
                attachments.forEach((file) => body.append("attachments", file));
                response = await API.post("/complaints", body, {
                    headers: { "Content-Type": "multipart/form-data" }
                });
            } else {
                response = await API.post("/complaints", complaint);
            }

            const data = response.data;
            const msg = data.departmentName
                ? `Complaint submitted and routed to ${data.departmentName}. An Admin will review it and manually assign maintenance staff.`
                : "Complaint submitted! Sent to administration for department review.";

            setSuccessMessage(msg);

            setForm({
                title: "",
                description: "",
                category: "Technical",
                building: "",
                floor: "",
                room: "",
                location: "",
                priority: "MEDIUM"
            });
            setAttachments([]);
            if (attachmentInputRef.current) {
                attachmentInputRef.current.value = "";
            }

            if (onSuccess) {
                onSuccess();
            }
        } catch (err) {
            console.error("Complaint submission error:", err.response?.data || err);
            const data = err.response?.data;
            setError(
                typeof data === "string"
                    ? data
                    : data?.message || "Unable to submit complaint."
            );
        } finally {
            setLoading(false);
        }
    };

    const supportReport = async (complaintId) => {
        try {
            setSupportingId(complaintId);
            setSimilarState((previous) => ({
                ...previous,
                error: ""
            }));
            const response = await API.post(
                `/complaints/${complaintId}/support`
            );
            setSimilarState((previous) => ({
                ...previous,
                reports: previous.reports.map((report) =>
                    report.id === complaintId ? response.data : report
                )
            }));
        } catch (err) {
            console.error("Similar complaint support error:", err.response?.data || err);
            setSimilarState((previous) => ({
                ...previous,
                error: err.response?.data?.message || "Unable to support this report."
            }));
        } finally {
            setSupportingId(null);
        }
    };

    return (
        <div className="student-card">
            <h2>Submit a Complaint</h2>
            <p className="student-muted">
                Report an issue. The system routes it to the relevant department for Admin review and manual staff assignment.
            </p>

            {error && <div className="student-error" role="alert">{error}</div>}
            {successMessage && (
                <div className="student-success" role="status">
                    {successMessage}
                </div>
            )}

            <form className="complaint-form" onSubmit={handleSubmit}>
                <div className="form-field">
                    <label htmlFor="complaint-title">Complaint title</label>
                    <input
                        id="complaint-title"
                        name="title"
                        value={form.title}
                        onChange={handleChange}
                        placeholder="Example: Classroom fan not working"
                        required
                    />
                </div>

                <div className="form-field">
                    <label htmlFor="complaint-building">Building</label>
                    <input
                        id="complaint-building"
                        name="building"
                        value={form.building}
                        onChange={handleChange}
                        maxLength="100"
                        placeholder="Example: Block A"
                    />
                </div>

                <div className="form-field">
                    <label htmlFor="complaint-floor">Floor</label>
                    <input
                        id="complaint-floor"
                        name="floor"
                        value={form.floor}
                        onChange={handleChange}
                        maxLength="50"
                        placeholder="Example: 2"
                    />
                </div>

                <div className="form-field">
                    <label htmlFor="complaint-room">Room</label>
                    <input
                        id="complaint-room"
                        name="room"
                        value={form.room}
                        onChange={handleChange}
                        maxLength="80"
                        placeholder="Example: 203"
                    />
                </div>

                <div className="form-field">
                    <label htmlFor="complaint-location">Other location details</label>
                    <input
                        id="complaint-location"
                        name="location"
                        value={form.location}
                        onChange={handleChange}
                        maxLength="200"
                        placeholder="Near the library entrance"
                    />
                </div>

                <div className="form-field">
                    <label htmlFor="complaint-category">Category</label>
                    <select
                        id="complaint-category"
                        name="category"
                        value={form.category}
                        onChange={handleChange}
                    >
                        <option value="Technical">Technical</option>
                        <option value="Electrical">Electrical</option>
                        <option value="Plumbing">Plumbing</option>
                        <option value="Civil">Civil</option>
                        <option value="Other">Other / Not sure</option>
                    </select>
                </div>

                {(similarLoading || similarError || similarReports.length > 0) && (
                    <div className="form-field form-field-wide similar-reports">
                        {similarLoading && (
                            <p className="student-muted" role="status">
                                Checking for similar open reports…
                            </p>
                        )}
                        {similarError && (
                            <p className="student-error" role="alert">
                                {similarError}
                            </p>
                        )}
                        {similarReports.length > 0 && (
                            <section aria-label="Similar open complaints">
                                <h3>Already reported nearby?</h3>
                                <p className="student-muted">
                                    These open reports match the category and location.
                                    Support one to show staff that more people are affected,
                                    or continue submitting a separate report.
                                </p>
                                <div className="similar-report-list">
                                    {similarReports.map((report) => (
                                        <article className="similar-report" key={report.id}>
                                            <div>
                                                <h4>{report.title}</h4>
                                                <p>
                                                    Complaint #{report.id} · {report.status.replace(/_/g, " ")}
                                                </p>
                                                <p>{report.location}</p>
                                            </div>
                                            <button
                                                type="button"
                                                onClick={() => supportReport(report.id)}
                                                disabled={report.supportedByCurrentUser || supportingId === report.id}
                                            >
                                                {report.supportedByCurrentUser
                                                    ? `Supported · ${report.supportCount}`
                                                    : supportingId === report.id
                                                        ? "Supporting…"
                                                        : `Support · ${report.supportCount}`}
                                            </button>
                                        </article>
                                    ))}
                                </div>
                            </section>
                        )}
                    </div>
                )}

                <div className="form-field">
                    <label htmlFor="complaint-priority">Priority</label>
                    <select
                        id="complaint-priority"
                        name="priority"
                        value={form.priority}
                        onChange={handleChange}
                    >
                        <option value="LOW">Low</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="HIGH">High</option>
                        <option value="URGENT">Urgent</option>
                    </select>
                </div>

                <div className="form-field form-field-wide">
                    <label htmlFor="complaint-description">Description</label>
                    <textarea
                        id="complaint-description"
                        name="description"
                        value={form.description}
                        onChange={handleChange}
                        placeholder="Describe the problem and how it affects you."
                        rows="4"
                        required
                    />
                </div>

                <div className="form-field form-field-wide">
                    <label htmlFor="complaint-photos">
                        Photos (optional, up to 3; JPEG or PNG, 5 MB each)
                    </label>
                    <input
                        id="complaint-photos"
                        ref={attachmentInputRef}
                        type="file"
                        accept="image/jpeg,image/png"
                        multiple
                        onChange={handleAttachmentChange}
                    />
                    {attachments.length > 0 && (
                        <p className="student-muted" aria-live="polite">
                            Selected: {attachments.map((file) => file.name).join(", ")}
                        </p>
                    )}
                </div>

                <button className="student-primary-btn" disabled={loading}>
                    {loading ? "Submitting..." : "Submit Complaint"}
                </button>
            </form>
        </div>
    );
}

export default ComplaintForm;
