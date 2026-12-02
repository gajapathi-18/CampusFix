import { useCallback, useEffect, useMemo, useState } from "react";
import API from "../api/axiosConfig";
import ComplaintAttachments from "./ComplaintAttachments";
import ComplaintDiscussion from "./ComplaintDiscussion";
import ComplaintSla from "./ComplaintSla";
import ComplaintTimeline from "./ComplaintTimeline";

function AdminComplaintList({ refreshKey, onAssigned }) {
    const [complaints, setComplaints] = useState([]);
    const [searchTerm, setSearchTerm] = useState("");
    const [status, setStatus] = useState("");
    const [priority, setPriority] = useState("");
    const [category, setCategory] = useState("");
    const [departmentId, setDepartmentId] = useState("");
    const [showUnassignedOnly, setShowUnassignedOnly] = useState(false);
    const [departments, setDepartments] = useState([]);
    const [staffByDepartment, setStaffByDepartment] = useState({});
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [staffIds, setStaffIds] = useState({});
    const [deptOverrides, setDeptOverrides] = useState({});

    const filteredComplaints = useMemo(() => {
        const query = searchTerm.trim().toLocaleLowerCase();
        if (!query) return complaints;

        return complaints.filter((complaint) =>
            [
                complaint.id,
                complaint.title,
                complaint.description,
                complaint.category,
                complaint.location,
                complaint.departmentName,
                complaint.userName,
                complaint.assignedStaffName,
                complaint.status,
                complaint.priority
            ].some((value) =>
                String(value ?? "").toLocaleLowerCase().includes(query)
            )
        );
    }, [complaints, searchTerm]);

    const fetchComplaints = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            if (showUnassignedOnly) {
                const response = await API.get("/admin/complaints/unassigned");
                setComplaints(Array.isArray(response.data) ? response.data : []);
            } else {
                const params = {};
                if (status) params.status = status;
                if (priority) params.priority = priority;
                if (category) params.category = category;
                if (departmentId) params.departmentId = departmentId;

                const response = await API.get("/admin/complaints", { params });
                setComplaints(Array.isArray(response.data) ? response.data : []);
            }
        } catch (err) {
            console.error("Admin complaints error:", err.response?.data || err);
            setError("Unable to load complaints.");
        } finally {
            setLoading(false);
        }
    }, [status, priority, category, departmentId, showUnassignedOnly]);

    useEffect(() => {
        const timer = setTimeout(fetchComplaints, 0);
        return () => clearTimeout(timer);
    }, [fetchComplaints, refreshKey]);

    useEffect(() => {
        let cancelled = false;
        API.get("/departments")
            .then((response) => {
                if (!cancelled) {
                    setDepartments(Array.isArray(response.data) ? response.data : []);
                }
            })
            .catch((err) => {
                console.error("Department loading error:", err.response?.data || err);
                if (!cancelled) setError("Unable to load departments.");
            });

        return () => {
            cancelled = true;
        };
    }, [refreshKey]);

    useEffect(() => {
        const departmentIds = [
            ...new Set([
                ...complaints.map((c) => c.departmentId).filter(Boolean),
                ...departments.map((d) => d.id)
            ])
        ];
        let cancelled = false;

        Promise.all(
            departmentIds.map(async (id) => {
                const response = await API.get(`/departments/${id}/maintenance-staff`);
                return [id, Array.isArray(response.data) ? response.data : []];
            })
        )
            .then((results) => {
                if (!cancelled) {
                    setStaffByDepartment(Object.fromEntries(results));
                }
            })
            .catch((err) => {
                console.error("Maintenance staff loading error:", err.response?.data || err);
                if (!cancelled) setError("Unable to load department maintenance staff.");
            });

        return () => {
            cancelled = true;
        };
    }, [complaints, departments]);

    const updatePriority = async (complaintId, newPriority) => {
        try {
            await API.patch(`/admin/complaints/${complaintId}/priority`, {
                priority: newPriority
            });
            await fetchComplaints();
        } catch (err) {
            console.error("Priority update error:", err.response?.data || err);
            setError("Unable to update priority. Check the backend response.");
        }
    };

    const routeDepartment = async (complaintId) => {
        const selectedDeptId = deptOverrides[complaintId];
        if (!selectedDeptId) {
            setError("Please select a department to route to.");
            return;
        }

        try {
            await API.patch(
                `/admin/complaints/${complaintId}/department?departmentId=${selectedDeptId}`
            );
            setError("");
            await fetchComplaints();
        } catch (err) {
            console.error("Department routing error:", err.response?.data || err);
            setError("Unable to route department. Check backend response.");
        }
    };

    const assignComplaint = async (complaintId) => {
        const maintenanceUserId = Number(staffIds[complaintId]);

        if (!maintenanceUserId || maintenanceUserId < 1) {
            setError("Select maintenance staff from the complaint's department.");
            return;
        }

        try {
            await API.post(`/complaints/${complaintId}/assign`, {
                maintenanceUserId
            });

            setError("");
            await fetchComplaints();
            if (onAssigned) onAssigned();
        } catch (err) {
            console.error("Assignment error:", err.response?.data || err);
            setError("Unable to assign complaint. Check the staff ID and backend response.");
        }
    };

    const autoAssignComplaint = async (complaintId) => {
        try {
            await API.post(`/admin/complaints/${complaintId}/auto-assign`);

            setError("");
            await fetchComplaints();
            if (onAssigned) onAssigned();
        } catch (err) {
            console.error("Auto-assign error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to auto-assign this complaint.");
        }
    };

    const exportComplaints = () => {
        const columns = [
            ["Complaint ID", "id"],
            ["Title", "title"],
            ["Description", "description"],
            ["Category", "category"],
            ["Location", "location"],
            ["Department", "departmentName"],
            ["Priority", "priority"],
            ["Status", "status"],
            ["Submitter", "userName"],
            ["Assigned Staff", "assignedStaffName"]
        ];
        const escapeCell = (value) => {
            const text = String(value ?? "");
            const safeText = /^[\t\r\n ]*[=+\-@]/.test(text)
                ? `'${text}`
                : text;
            return `"${safeText.replaceAll('"', '""')}"`;
        };
        const csvRows = [
            columns.map(([label]) => label),
            ...filteredComplaints.map((complaint) =>
                columns.map(([, key]) => complaint[key])
            )
        ];
        const csv = csvRows
            .map((row) => row.map(escapeCell).join(","))
            .join("\r\n");
        const file = new Blob(["\uFEFF", csv], {
            type: "text/csv;charset=utf-8"
        });
        const url = URL.createObjectURL(file);
        const link = document.createElement("a");
        link.href = url;
        link.download = `campusfix-complaints-${new Date().toISOString().slice(0, 10)}.csv`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 0);
    };

    return (
        <section className="admin-panel">
            <div className="admin-panel-heading">
                <div>
                    <h2>Complaint Management</h2>
                    <p>Review, route, prioritize and assign campus complaints, manually or automatically.</p>
                </div>
            </div>

            <div className="admin-complaint-tools">
                <label className="admin-search">
                    <span>Search complaints</span>
                    <input
                        type="search"
                        value={searchTerm}
                        onChange={(event) => setSearchTerm(event.target.value)}
                        placeholder="Search title, ID, location, submitter..."
                        aria-label="Search complaints by title, ID, details, or people"
                    />
                </label>
                <div className="admin-export-group">
                    <span className="admin-result-count" aria-live="polite">
                        Showing {filteredComplaints.length} of {complaints.length}
                    </span>
                    <button
                        className="admin-export-button"
                        type="button"
                        onClick={exportComplaints}
                        disabled={loading || filteredComplaints.length === 0}
                    >
                        Export CSV
                    </button>
                </div>
            </div>

            <div className="admin-filters">
                <button
                    type="button"
                    style={{
                        background: showUnassignedOnly ? "#e11d48" : "#f1f5f9",
                        color: showUnassignedOnly ? "#ffffff" : "#334155",
                        fontWeight: "600",
                        padding: "8px 14px",
                        borderRadius: "8px",
                        border: "1px solid #cbd5e1",
                        cursor: "pointer"
                    }}
                    onClick={() => setShowUnassignedOnly((prev) => !prev)}
                >
                    {showUnassignedOnly ? "★ Showing Unassigned Queue" : "View Unassigned Queue"}
                </button>

                {!showUnassignedOnly && (
                    <>
                        <select
                            aria-label="Filter by status"
                            value={status}
                            onChange={(e) => setStatus(e.target.value)}
                        >
                            <option value="">All Statuses</option>
                            <option value="SUBMITTED">Submitted</option>
                            <option value="ASSIGNED">Assigned</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="RESOLVED">Resolved</option>
                            <option value="REJECTED">Rejected</option>
                            <option value="CLOSED">Closed</option>
                        </select>

                        <select
                            aria-label="Filter by priority"
                            value={priority}
                            onChange={(e) => setPriority(e.target.value)}
                        >
                            <option value="">All Priorities</option>
                            <option value="LOW">Low</option>
                            <option value="MEDIUM">Medium</option>
                            <option value="HIGH">High</option>
                            <option value="URGENT">Urgent</option>
                        </select>

                        <select
                            aria-label="Filter by category"
                            value={category}
                            onChange={(e) => setCategory(e.target.value)}
                        >
                            <option value="">All Categories</option>
                            <option value="Technical">Technical</option>
                            <option value="Electrical">Electrical</option>
                            <option value="Plumbing">Plumbing</option>
                            <option value="Civil">Civil</option>
                        </select>

                        <select
                            aria-label="Filter by department"
                            value={departmentId}
                            onChange={(e) => setDepartmentId(e.target.value)}
                        >
                            <option value="">All Departments</option>
                            {departments.map((department) => (
                                <option key={department.id} value={department.id}>
                                    {department.name}
                                </option>
                            ))}
                        </select>
                    </>
                )}

                <button type="button" onClick={fetchComplaints}>
                    Refresh
                </button>
            </div>

            {loading && <p>Loading complaints...</p>}
            {error && <div className="admin-error">{error}</div>}

            {!loading && !error && complaints.length === 0 && (
                <div className="admin-empty">
                    {showUnassignedOnly ? "No complaints pending assignment." : "No complaints found."}
                </div>
            )}

            {!loading &&
                complaints.length > 0 &&
                filteredComplaints.length === 0 && (
                    <div className="admin-empty">
                        No complaints match your search.
                    </div>
                )}

            {!loading &&
                filteredComplaints.map((complaint) => {
                    const terminal = ["RESOLVED", "REJECTED", "CLOSED"].includes(complaint.status);
                    return (
                        <article className="admin-complaint" key={complaint.id}>
                            <div className="admin-complaint-top">
                                <div>
                                    <h3>{complaint.title}</h3>
                                    <span>Complaint #{complaint.id}</span>
                                </div>
                                <span className={`admin-status ${(complaint.status || "").toLowerCase()}`}>
                                    {complaint.status}
                                </span>
                            </div>

                            <p className="admin-description">{complaint.description}</p>

                            <ComplaintAttachments
                                complaintId={complaint.id}
                                attachmentCount={complaint.attachmentCount}
                            />
                            <ComplaintDiscussion complaintId={complaint.id} />

                            <div className="admin-complaint-info">
                                <span>Category: {complaint.category}</span>
                                <span>Location: {complaint.location}</span>
                                <span style={{ fontWeight: complaint.departmentName ? "600" : "bold", color: complaint.departmentName ? "inherit" : "#e11d48" }}>
                                    Department: {complaint.departmentName || "Needs Classification"}
                                </span>
                                <span>Priority: {complaint.priority}</span>
                                {complaint.supportCount > 0 && (
                                    <span>Community support: {complaint.supportCount}</span>
                                )}
                                <span>Submitter: {complaint.userName || "Student / Teacher"}</span>
                                <span style={{ fontWeight: "600", color: complaint.assignedStaffName ? "#047857" : "#b45309" }}>
                                    Staff: {complaint.assignedStaffName || "Unassigned"}
                                </span>
                            </div>

                            <ComplaintSla complaint={complaint} />
                            <ComplaintTimeline complaintId={complaint.id} />

                            <div className="admin-actions" style={{ display: "flex", flexWrap: "wrap", gap: "16px", marginTop: "14px" }}>
                                <div>
                                    <label htmlFor={`priority-${complaint.id}`}>Change Priority</label>
                                    <select
                                        id={`priority-${complaint.id}`}
                                        value={complaint.priority}
                                        onChange={(e) => updatePriority(complaint.id, e.target.value)}
                                        disabled={terminal}
                                    >
                                        <option value="LOW">Low</option>
                                        <option value="MEDIUM">Medium</option>
                                        <option value="HIGH">High</option>
                                        <option value="URGENT">Urgent</option>
                                    </select>
                                </div>

                                {!terminal && (
                                    <>
                                        {/* Department Routing / Override */}
                                        <div>
                                            <label htmlFor={`dept-${complaint.id}`}>
                                                {complaint.departmentName ? "Re-route Department" : "Assign Department"}
                                            </label>
                                            <div className="admin-assign-control">
                                                <select
                                                    id={`dept-${complaint.id}`}
                                                    value={deptOverrides[complaint.id] || complaint.departmentId || ""}
                                                    onChange={(e) =>
                                                        setDeptOverrides((prev) => ({
                                                            ...prev,
                                                            [complaint.id]: e.target.value
                                                        }))
                                                    }
                                                >
                                                    <option value="">Select Department</option>
                                                    {departments.map((dept) => (
                                                        <option key={dept.id} value={dept.id}>
                                                            {dept.name}
                                                        </option>
                                                    ))}
                                                </select>
                                                <button
                                                    type="button"
                                                    onClick={() => routeDepartment(complaint.id)}
                                                >
                                                    Route
                                                </button>
                                            </div>
                                        </div>

                                        {/* Staff Manual Assignment */}
                                        {complaint.departmentId && (
                                            <div>
                                                <label htmlFor={`staff-${complaint.id}`}>
                                                    Assign {complaint.departmentName} Staff
                                                </label>
                                                <div className="admin-assign-control">
                                                    <select
                                                        id={`staff-${complaint.id}`}
                                                        value={staffIds[complaint.id] || complaint.assignedStaffId || ""}
                                                        onChange={(e) =>
                                                            setStaffIds((previous) => ({
                                                                ...previous,
                                                                [complaint.id]: e.target.value
                                                            }))
                                                        }
                                                    >
                                                        <option value="">Select Staff Member</option>
                                                        {(staffByDepartment[complaint.departmentId] || []).map((staff) => (
                                                            <option key={staff.id} value={staff.id}>
                                                                {staff.name}
                                                            </option>
                                                        ))}
                                                    </select>
                                                    <button
                                                        type="button"
                                                        onClick={() => assignComplaint(complaint.id)}
                                                        disabled={!(staffByDepartment[complaint.departmentId] || []).length}
                                                    >
                                                        Assign
                                                    </button>
                                                    <button
                                                        type="button"
                                                        className="admin-auto-assign-button"
                                                        onClick={() => autoAssignComplaint(complaint.id)}
                                                        disabled={!(staffByDepartment[complaint.departmentId] || []).length}
                                                        title="Assign to the least-loaded staff member"
                                                    >
                                                        Auto-assign
                                                    </button>
                                                </div>
                                            </div>
                                        )}
                                    </>
                                )}
                            </div>
                        </article>
                    );
                })}
        </section>
    );
}

export default AdminComplaintList;
