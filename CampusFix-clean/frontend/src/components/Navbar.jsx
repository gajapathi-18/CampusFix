import { Link } from "react-router-dom";
import { GraduationCap } from "lucide-react";
import { useAuth } from "../context/useAuth";
import NotificationBell from "./NotificationBell";

function Navbar() {
    const { user } = useAuth();

    const getDashboardPath = () => {
        if (!user) return "/";
        if (user.role === "ADMIN") return "/admin/dashboard";
        if (user.role === "MAINTENANCE") return "/maintenance/dashboard";
        return "/student/dashboard";
    };

    return (
        <nav className="navbar">
            <Link to="/" className="brand">
                <GraduationCap size={30} />
                <span>CampusFix</span>
            </Link>

            <div className="nav-links">
                <Link to="/">Home</Link>
                {user ? (
                    <>
                        <Link to={getDashboardPath()}>Dashboard</Link>
                        <NotificationBell />
                        <span style={{ fontSize: "13px", fontWeight: "600", color: "#64748b" }}>
                            {user.name} ({user.role})
                        </span>
                    </>
                ) : (
                    <>
                        <Link to="/login">Login</Link>
                        <Link to="/admin/login" className="nav-admin-login">
                            Admin Login
                        </Link>
                        <Link to="/register" className="nav-register">
                            Get Started
                        </Link>
                    </>
                )}
            </div>
        </nav>
    );
}

export default Navbar;
