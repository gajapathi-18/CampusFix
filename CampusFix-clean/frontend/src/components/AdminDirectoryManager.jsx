import { useEffect, useState } from "react";
import API from "../api/axiosConfig";

function AdminDirectoryManager({ onChange }) {
    const [departments, setDepartments] = useState([]);
    const [departmentForm, setDepartmentForm] = useState({
        name: "",
        description: ""
    });
    const [staffForm, setStaffForm] = useState({
        name: "",
        email: "",
        password: "",
        phone: "",
        departmentId: ""
    });
    const [campusUserForm, setCampusUserForm] = useState({
        name: "",
        email: "",
        password: "",
        phone: "",
        role: "STUDENT"
    });
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [saving, setSaving] = useState(false);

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
    }, []);

    const createDepartment = async (event) => {
        event.preventDefault();
        setSaving(true);
        setError("");
        setMessage("");

        try {
            await API.post("/departments", departmentForm);
            setDepartmentForm({ name: "", description: "" });
            setMessage("Department created.");
            const response = await API.get("/departments");
            setDepartments(Array.isArray(response.data) ? response.data : []);
            onChange();
        } catch (err) {
            console.error("Department creation error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to create department.");
        } finally {
            setSaving(false);
        }
    };

    const createStaff = async (event) => {
        event.preventDefault();
        setSaving(true);
        setError("");
        setMessage("");

        try {
            await API.post("/users/maintenance", {
                ...staffForm,
                departmentId: Number(staffForm.departmentId)
            });
            setStaffForm({
                name: "",
                email: "",
                password: "",
                phone: "",
                departmentId: ""
            });
            setMessage("Maintenance account created.");
            onChange();
        } catch (err) {
            console.error("Maintenance account creation error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to create maintenance account.");
        } finally {
            setSaving(false);
        }
    };

    const createCampusUser = async (event) => {
        event.preventDefault();
        setSaving(true);
        setError("");
        setMessage("");

        try {
            await API.post("/admin/users", campusUserForm);
            setCampusUserForm({
                name: "",
                email: "",
                password: "",
                phone: "",
                role: "STUDENT"
            });
            setMessage("Campus account created. Share the initial password securely.");
            onChange();
        } catch (err) {
            console.error("Campus account creation error:", err.response?.data || err);
            setError(err.response?.data?.message || "Unable to create campus account.");
        } finally {
            setSaving(false);
        }
    };

    return (
        <section className="admin-panel">
            <div className="admin-panel-heading">
                <div>
                    <h2>Campus Directory Management</h2>
                    <p>Create departments and provision approved campus accounts.</p>
                </div>
            </div>

            {message && <div className="admin-success">{message}</div>}
            {error && <div className="admin-error">{error}</div>}

            <div className="admin-directory-grid">
                <form className="admin-directory-form" onSubmit={createDepartment}>
                    <h3>Add department</h3>
                    <label htmlFor="department-name">Department name</label>
                    <input
                        id="department-name"
                        required
                        maxLength="100"
                        value={departmentForm.name}
                        onChange={(event) => setDepartmentForm((previous) => ({
                            ...previous,
                            name: event.target.value
                        }))}
                    />
                    <label htmlFor="department-description">Description</label>
                    <textarea
                        id="department-description"
                        maxLength="500"
                        value={departmentForm.description}
                        onChange={(event) => setDepartmentForm((previous) => ({
                            ...previous,
                            description: event.target.value
                        }))}
                    />
                    <button disabled={saving}>
                        {saving ? "Saving..." : "Add department"}
                    </button>
                </form>

                <form className="admin-directory-form" onSubmit={createStaff}>
                    <h3>Add maintenance staff</h3>
                    <label htmlFor="staff-name">Full name</label>
                    <input
                        id="staff-name"
                        required
                        maxLength="100"
                        value={staffForm.name}
                        onChange={(event) => setStaffForm((previous) => ({
                            ...previous,
                            name: event.target.value
                        }))}
                    />
                    <label htmlFor="staff-email">Email</label>
                    <input
                        id="staff-email"
                        type="email"
                        required
                        value={staffForm.email}
                        onChange={(event) => setStaffForm((previous) => ({
                            ...previous,
                            email: event.target.value
                        }))}
                    />
                    <label htmlFor="staff-password">Temporary password</label>
                    <input
                        id="staff-password"
                        type="password"
                        minLength="12"
                        maxLength="72"
                        required
                        value={staffForm.password}
                        onChange={(event) => setStaffForm((previous) => ({
                            ...previous,
                            password: event.target.value
                        }))}
                    />
                    <label htmlFor="staff-phone">Phone (optional)</label>
                    <input
                        id="staff-phone"
                        type="tel"
                        maxLength="15"
                        value={staffForm.phone}
                        onChange={(event) => setStaffForm((previous) => ({
                            ...previous,
                            phone: event.target.value
                        }))}
                    />
                    <label htmlFor="staff-department">Department</label>
                    <select
                        id="staff-department"
                        required
                        value={staffForm.departmentId}
                        onChange={(event) => setStaffForm((previous) => ({
                            ...previous,
                            departmentId: event.target.value
                        }))}
                    >
                        <option value="">Select department</option>
                        {departments.map((department) => (
                            <option key={department.id} value={department.id}>
                                {department.name}
                            </option>
                        ))}
                    </select>
                    <button disabled={saving || departments.length === 0}>
                        {saving ? "Saving..." : "Create staff account"}
                    </button>
                </form>

                <form className="admin-directory-form" onSubmit={createCampusUser}>
                    <h3>Add student or staff</h3>
                    <label htmlFor="campus-user-name">Full name</label>
                    <input
                        id="campus-user-name"
                        required
                        maxLength="100"
                        value={campusUserForm.name}
                        onChange={(event) => setCampusUserForm((previous) => ({
                            ...previous,
                            name: event.target.value
                        }))}
                    />
                    <label htmlFor="campus-user-email">Campus email</label>
                    <input
                        id="campus-user-email"
                        type="email"
                        required
                        maxLength="150"
                        value={campusUserForm.email}
                        onChange={(event) => setCampusUserForm((previous) => ({
                            ...previous,
                            email: event.target.value
                        }))}
                    />
                    <label htmlFor="campus-user-password">Initial password</label>
                    <input
                        id="campus-user-password"
                        type="password"
                        minLength="12"
                        maxLength="72"
                        required
                        value={campusUserForm.password}
                        onChange={(event) => setCampusUserForm((previous) => ({
                            ...previous,
                            password: event.target.value
                        }))}
                    />
                    <label htmlFor="campus-user-phone">Phone (optional)</label>
                    <input
                        id="campus-user-phone"
                        type="tel"
                        maxLength="15"
                        value={campusUserForm.phone}
                        onChange={(event) => setCampusUserForm((previous) => ({
                            ...previous,
                            phone: event.target.value
                        }))}
                    />
                    <label htmlFor="campus-user-role">Account type</label>
                    <select
                        id="campus-user-role"
                        value={campusUserForm.role}
                        onChange={(event) => setCampusUserForm((previous) => ({
                            ...previous,
                            role: event.target.value
                        }))}
                    >
                        <option value="STUDENT">Student</option>
                        <option value="STAFF">Teacher / Staff</option>
                    </select>
                    <button disabled={saving}>
                        {saving ? "Saving..." : "Create campus account"}
                    </button>
                </form>
            </div>
        </section>
    );
}

export default AdminDirectoryManager;
