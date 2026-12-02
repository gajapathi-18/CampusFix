import { useCallback, useEffect, useState } from "react";
import { Users, Zap } from "lucide-react";
import API from "../api/axiosConfig";

function AdminWorkloadPanel({ refreshKey, onChange }) {
    const [workload, setWorkload] = useState([]);
    const [settings, setSettings] = useState(null);
    const [loading, setLoading] = useState(true);
    const [working, setWorking] = useState(false);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");

    const loadWorkload = useCallback(async () => {
        try {
            const [workloadResponse, settingsResponse] = await Promise.all([
                API.get("/admin/staff-workload"),
                API.get("/admin/auto-assign/settings")
            ]);
            setWorkload(Array.isArray(workloadResponse.data) ? workloadResponse.data : []);
            setSettings(settingsResponse.data || null);
            setError("");
        } catch (err) {
            console.error("Workload loading error:", err.response?.data || err);
            setError("Unable to load staff workload.");
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        const timer = setTimeout(loadWorkload, 0);
        return () => clearTimeout(timer);
    }, [loadWorkload, refreshKey]);

    const assignPending = async () => {
        setWorking(true);
        setMessage("");
        setError("");

        try {
            const response = await API.post("/admin/complaints/auto-assign");
            const { assigned = 0, remaining = 0 } = response.data || {};
            setMessage(
                `Assigned ${assigned} complaint${assigned === 1 ? "" : "s"}. ` +
                `${remaining} still waiting for available staff or a department.`
            );
            if (onChange) onChange();
        } catch (err) {
            console.error("Auto-assign error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to auto-assign complaints.");
        } finally {
            setWorking(false);
        }
    };

    const capacity = settings?.maxActiveTasks || 10;

    return (
        <section className="admin-panel">
            <div className="admin-panel-heading">
                <div>
                    <h2><Users size={20} /> Staff Workload</h2>
                    <p className="admin-muted">
                        {settings?.enabled
                            ? `Auto-assignment is on: new complaints go to the least-loaded staff member (up to ${capacity} open tasks each; urgent work ignores the limit).`
                            : "Auto-assignment is off. Complaints wait for manual assignment."}
                    </p>
                </div>

                <button
                    type="button"
                    className="admin-export-button"
                    onClick={assignPending}
                    disabled={working}
                >
                    <Zap size={16} /> {working ? "Assigning..." : "Auto-assign pending"}
                </button>
            </div>

            {error && <div className="admin-error">{error}</div>}
            {message && <div className="admin-success" role="status">{message}</div>}

            {loading ? (
                <p>Loading staff workload...</p>
            ) : workload.length === 0 ? (
                <div className="admin-empty">No active maintenance staff yet.</div>
            ) : (
                <div className="admin-workload-list">
                    {workload.map((staff) => {
                        const percent = Math.min(100, Math.round((staff.activeTasks / capacity) * 100));
                        const full = staff.activeTasks >= capacity;

                        return (
                            <div className="admin-workload-row" key={staff.staffId}>
                                <div className="admin-workload-name">
                                    <strong>{staff.staffName}</strong>
                                    <span>{staff.departmentName}</span>
                                </div>
                                <div
                                    className="admin-workload-bar"
                                    role="progressbar"
                                    aria-valuemin={0}
                                    aria-valuemax={capacity}
                                    aria-valuenow={Math.min(staff.activeTasks, capacity)}
                                    aria-label={`${staff.staffName} open tasks`}
                                >
                                    <div
                                        className={full ? "admin-workload-fill full" : "admin-workload-fill"}
                                        style={{ width: `${percent}%` }}
                                    />
                                </div>
                                <span className="admin-workload-count">
                                    {staff.activeTasks} / {capacity}
                                </span>
                            </div>
                        );
                    })}
                </div>
            )}
        </section>
    );
}

export default AdminWorkloadPanel;
