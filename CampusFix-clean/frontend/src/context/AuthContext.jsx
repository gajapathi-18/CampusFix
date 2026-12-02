import { useEffect, useState } from "react";
import API from "../api/axiosConfig";
import AuthContext from "./authContext";

export function AuthProvider({ children }) {
    const [user, setUser] = useState(() => {
        const savedUser = sessionStorage.getItem("campusfix_user");
        return savedUser ? JSON.parse(savedUser) : null;
    });

    useEffect(() => {
        if (!sessionStorage.getItem("campusfix_user")) return undefined;

        let cancelled = false;
        API.get("/users/me")
            .then((response) => {
                if (!cancelled) {
                    setUser(response.data);
                    sessionStorage.setItem(
                        "campusfix_user", JSON.stringify(response.data));
                }
            })
            .catch((err) => {
                console.error("Session restore error:", err.response?.data || err);
                if (!cancelled) {
                    setUser(null);
                    sessionStorage.removeItem("campusfix_user");
                }
            });

        return () => {
            cancelled = true;
        };
    }, []);

    const login = async (email, password) => {
        await API.get("/users/csrf");
        const response = await API.post("/users/login", {
            email,
            password
        });

        const userData = response.data;

        setUser(userData);
        sessionStorage.setItem("campusfix_user", JSON.stringify(userData));

        return userData;
    };

    const register = async (formData) => {
        await API.get("/users/csrf");
        const response = await API.post("/users/register", formData);
        return response.data;
    };

    const logout = async () => {
        await API.get("/users/csrf");
        await API.post("/users/logout");
        setUser(null);
        sessionStorage.removeItem("campusfix_user");
    };

    return (
        <AuthContext.Provider value={{ user, login, register, logout }}>
            {children}
        </AuthContext.Provider>
    );
}
