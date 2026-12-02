import { useCallback, useEffect, useState, useRef } from "react";
import { Bell, Check, Clock } from "lucide-react";
import API from "../api/axiosConfig";
import { useAuth } from "../context/useAuth";

function NotificationBell() {
    const { user } = useAuth();
    const [notifications, setNotifications] = useState([]);
    const [unreadCount, setUnreadCount] = useState(0);
    const [isOpen, setIsOpen] = useState(false);
    const [loading, setLoading] = useState(false);
    const dropdownRef = useRef(null);

    const loadNotifications = useCallback(async () => {
        if (!user) return;
        try {
            const [listRes, countRes] = await Promise.all([
                API.get("/notifications"),
                API.get("/notifications/unread-count")
            ]);
            setNotifications(Array.isArray(listRes.data) ? listRes.data : []);
            setUnreadCount(countRes.data?.unreadCount || 0);
        } catch (err) {
            console.error("Failed to load notifications:", err);
        }
    }, [user]);

    useEffect(() => {
        if (!user) return;

        const initialLoad = setTimeout(() => {
            void loadNotifications();
        }, 0);
        const interval = setInterval(() => {
            void loadNotifications();
        }, 15000);

        return () => {
            clearTimeout(initialLoad);
            clearInterval(interval);
        };
    }, [user, loadNotifications]);

    useEffect(() => {
        const handleClickOutside = (event) => {
            if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
                setIsOpen(false);
            }
        };
        document.addEventListener("mousedown", handleClickOutside);
        return () => document.removeEventListener("mousedown", handleClickOutside);
    }, []);

    const markAsRead = async (id, e) => {
        e.stopPropagation();
        try {
            await API.patch(`/notifications/${id}/read`);
            setNotifications((prev) =>
                prev.map((n) => (n.id === id ? { ...n, read: true } : n))
            );
            setUnreadCount((prev) => Math.max(0, prev - 1));
        } catch (err) {
            console.error("Failed to mark notification as read:", err);
        }
    };

    const markAllRead = async () => {
        try {
            setLoading(true);
            await API.patch("/notifications/read-all");
            setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
            setUnreadCount(0);
        } catch (err) {
            console.error("Failed to mark all as read:", err);
        } finally {
            setLoading(false);
        }
    };

    if (!user) return null;

    return (
        <div className="notification-bell-container" ref={dropdownRef} style={{ position: "relative" }}>
            <button
                type="button"
                className="notification-bell-btn"
                onClick={() => setIsOpen((prev) => !prev)}
                aria-label="Notifications"
                style={{
                    background: "none",
                    border: "none",
                    cursor: "pointer",
                    position: "relative",
                    display: "flex",
                    alignItems: "center",
                    padding: "6px",
                    color: "inherit"
                }}
            >
                <Bell size={22} />
                {unreadCount > 0 && (
                    <span
                        style={{
                            position: "absolute",
                            top: "0px",
                            right: "0px",
                            background: "#e11d48",
                            color: "white",
                            fontSize: "11px",
                            fontWeight: "bold",
                            borderRadius: "10px",
                            padding: "1px 6px",
                            minWidth: "16px",
                            textAlign: "center"
                        }}
                    >
                        {unreadCount > 9 ? "9+" : unreadCount}
                    </span>
                )}
            </button>

            {isOpen && (
                <div
                    className="notification-dropdown"
                    style={{
                        position: "absolute",
                        right: 0,
                        top: "42px",
                        width: "360px",
                        maxHeight: "440px",
                        overflowY: "auto",
                        background: "#ffffff",
                        boxShadow: "0 10px 25px rgba(0,0,0,0.15)",
                        borderRadius: "12px",
                        border: "1px solid #e2e8f0",
                        zIndex: 1000,
                        color: "#1e293b",
                        display: "flex",
                        flexDirection: "column"
                    }}
                >
                    <div
                        style={{
                            padding: "12px 16px",
                            borderBottom: "1px solid #e2e8f0",
                            display: "flex",
                            justifyContent: "space-between",
                            alignItems: "center",
                            background: "#f8fafc",
                            borderTopLeftRadius: "12px",
                            borderTopRightRadius: "12px"
                        }}
                    >
                        <strong style={{ fontSize: "14px" }}>Notifications</strong>
                        {unreadCount > 0 && (
                            <button
                                type="button"
                                onClick={markAllRead}
                                disabled={loading}
                                style={{
                                    background: "none",
                                    border: "none",
                                    color: "#2563eb",
                                    fontSize: "12px",
                                    cursor: "pointer",
                                    fontWeight: "600"
                                }}
                            >
                                Mark all read
                            </button>
                        )}
                    </div>

                    <div style={{ flex: 1, overflowY: "auto" }}>
                        {notifications.length === 0 ? (
                            <div style={{ padding: "24px 16px", textAlign: "center", color: "#64748b", fontSize: "13px" }}>
                                No notifications yet
                            </div>
                        ) : (
                            notifications.map((item) => (
                                <div
                                    key={item.id}
                                    style={{
                                        padding: "12px 16px",
                                        borderBottom: "1px solid #f1f5f9",
                                        background: item.read ? "#ffffff" : "#f0f7ff",
                                        transition: "background 0.2s ease",
                                        display: "flex",
                                        gap: "10px",
                                        alignItems: "flex-start"
                                    }}
                                >
                                    <div style={{ flex: 1 }}>
                                        <div
                                            style={{
                                                fontWeight: item.read ? "600" : "700",
                                                fontSize: "13px",
                                                color: item.read ? "#334155" : "#0f172a",
                                                marginBottom: "3px"
                                            }}
                                        >
                                            {item.title}
                                        </div>
                                        <p style={{ margin: 0, fontSize: "12px", color: "#475569", lineHeight: "1.4" }}>
                                            {item.message}
                                        </p>
                                        <div
                                            style={{
                                                marginTop: "4px",
                                                fontSize: "11px",
                                                color: "#94a3b8",
                                                display: "flex",
                                                alignItems: "center",
                                                gap: "4px"
                                            }}
                                        >
                                            <Clock size={11} />
                                            {item.createdAt
                                                ? new Date(item.createdAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }) +
                                                  " · " +
                                                  new Date(item.createdAt).toLocaleDateString()
                                                : ""}
                                        </div>
                                    </div>
                                    {!item.read && (
                                        <button
                                            type="button"
                                            onClick={(e) => markAsRead(item.id, e)}
                                            title="Mark as read"
                                            style={{
                                                background: "none",
                                                border: "none",
                                                color: "#3b82f6",
                                                cursor: "pointer",
                                                padding: "4px"
                                            }}
                                        >
                                            <Check size={16} />
                                        </button>
                                    )}
                                </div>
                            ))
                        )}
                    </div>
                </div>
            )}
        </div>
    );
}

export default NotificationBell;
