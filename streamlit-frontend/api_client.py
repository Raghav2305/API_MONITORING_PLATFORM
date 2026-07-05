import os
import requests
import streamlit as st

BASE_URL = os.getenv("BACKEND_URL", "http://localhost:8080")


def _headers():
    token = st.session_state.get("token", "")
    return {"Authorization": f"Bearer {token}", "Content-Type": "application/json"}


def _try_refresh():
    refresh_token = st.session_state.get("refresh_token")
    if not refresh_token:
        return False
    r = requests.post(f"{BASE_URL}/api/auth/refresh",
                      json={"refreshToken": refresh_token})
    if r.status_code == 200:
        data = r.json().get("data", {})
        st.session_state["token"] = data.get("accessToken")
        return True
    return False


def _data(response):
    """Unwrap ApiResponse envelope, raise on error."""
    if response.status_code == 401:
        if _try_refresh():
            st.rerun()
        st.session_state.clear()
        st.error("Session expired. Please log in again.")
        st.stop()
    try:
        body = response.json()
        if isinstance(body, dict) and "data" in body:
            return body["data"]
        return body
    except Exception:
        return None


# ── Auth ──────────────────────────────────────────────────────────────────────

def login(username: str, password: str):
    r = requests.post(f"{BASE_URL}/api/auth/login",
                      json={"username": username, "password": password})
    return r


def refresh_token(token: str):
    r = requests.post(f"{BASE_URL}/api/auth/refresh",
                      json={"refreshToken": token})
    return r


def logout(token: str):
    requests.post(f"{BASE_URL}/api/auth/logout",
                  json={"refreshToken": token})


def forgot_password(username: str):
    r = requests.post(f"{BASE_URL}/api/auth/forgot-password",
                      json={"username": username})
    return r


def reset_password(token: str, new_password: str):
    r = requests.post(f"{BASE_URL}/api/auth/reset-password",
                      json={"token": token, "newPassword": new_password})
    return r


# ── Services ──────────────────────────────────────────────────────────────────

def get_services():
    r = requests.get(f"{BASE_URL}/api/services", headers=_headers())
    return _data(r) or []


def register_service(payload: dict):
    r = requests.post(f"{BASE_URL}/api/services", json=payload, headers=_headers())
    return r


def deregister_service(service_id: int):
    r = requests.delete(f"{BASE_URL}/api/services/{service_id}", headers=_headers())
    return r


# ── Health Checks ─────────────────────────────────────────────────────────────

def get_latest_check(service_id: int):
    r = requests.get(f"{BASE_URL}/api/health/{service_id}/latest", headers=_headers())
    return _data(r)


def get_check_history(service_id: int, page: int = 0, size: int = 50):
    r = requests.get(f"{BASE_URL}/api/health/{service_id}/history",
                     params={"page": page, "size": size}, headers=_headers())
    result = _data(r)
    if isinstance(result, dict):
        return result.get("content", [])
    return []


# ── Metrics ───────────────────────────────────────────────────────────────────

def get_dashboard():
    r = requests.get(f"{BASE_URL}/api/metrics/dashboard", headers=_headers())
    return _data(r) or []


def get_uptime(service_id: int, days: int = 30):
    r = requests.get(f"{BASE_URL}/api/metrics/{service_id}/uptime",
                     params={"days": days}, headers=_headers())
    return _data(r)


def get_metrics_history(service_id: int, from_dt: str, to_dt: str):
    r = requests.get(f"{BASE_URL}/api/metrics/{service_id}/history",
                     params={"from": from_dt, "to": to_dt}, headers=_headers())
    return _data(r) or []


# ── Alerts ────────────────────────────────────────────────────────────────────

def get_alerts(service_id: int, resolved: bool = None):
    params = {}
    if resolved is not None:
        params["resolved"] = str(resolved).lower()
    r = requests.get(f"{BASE_URL}/api/alerts/{service_id}",
                     params=params, headers=_headers())
    return _data(r) or []


def resolve_alert(alert_id: int):
    r = requests.put(f"{BASE_URL}/api/alerts/{alert_id}/resolve", headers=_headers())
    return r


# ── Users ─────────────────────────────────────────────────────────────────────

def get_me():
    r = requests.get(f"{BASE_URL}/api/users/me", headers=_headers())
    return _data(r)


def get_users():
    r = requests.get(f"{BASE_URL}/api/users", headers=_headers())
    return _data(r) or []


def create_user(username: str, password: str, role: str, email: str = None):
    r = requests.post(f"{BASE_URL}/api/users",
                      json={"username": username, "password": password, "role": role, "email": email},
                      headers=_headers())
    return r


def deactivate_user(user_id: int):
    r = requests.put(f"{BASE_URL}/api/users/{user_id}/deactivate", headers=_headers())
    return r


def change_password(current_password: str, new_password: str):
    r = requests.put(f"{BASE_URL}/api/users/me/password",
                     json={"currentPassword": current_password, "newPassword": new_password},
                     headers=_headers())
    return r


# ── Reports ───────────────────────────────────────────────────────────────────

def generate_report(service_id: int, from_dt: str, to_dt: str):
    r = requests.post(f"{BASE_URL}/api/reports/{service_id}/generate",
                      params={"from": from_dt, "to": to_dt}, headers=_headers())
    return r


def get_reports(service_id: int):
    r = requests.get(f"{BASE_URL}/api/reports/{service_id}", headers=_headers())
    return _data(r) or []


def download_report(filename: str):
    r = requests.get(f"{BASE_URL}/api/reports/download/{filename}", headers=_headers())
    return r
