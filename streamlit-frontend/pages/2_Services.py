import streamlit as st
import pandas as pd
import api_client as api
from sidebar import show_sidebar

st.set_page_config(page_title="Services", layout="wide")
show_sidebar()

is_admin = st.session_state.get("role") == "ADMIN"

st.title("Registered Services")

# ── Service list ──────────────────────────────────────────────────────────────

services = api.get_services()
dashboard = {s.get("serviceId"): s for s in (api.get_dashboard() or [])}

STATUS_EMOJI = {"UP": "🟢", "DOWN": "🔴", "DEGRADED": "🟡"}

if services:
    rows = [{
        "Status": STATUS_EMOJI.get(dashboard.get(s.get("id"), {}).get("latestStatus"), "⚪"),
        "ID": s.get("id"),
        "Name": s.get("name"),
        "Base URL": s.get("baseUrl"),
        "Owner": s.get("ownerUsername") or "—",
        "Owner Email": s.get("ownerEmail"),
        "Active": s.get("active"),
        "Created At": s.get("createdAt"),
    } for s in services]
    st.dataframe(pd.DataFrame(rows), use_container_width=True, hide_index=True)
else:
    st.info("No services registered yet.")

st.divider()

# ── Register new service ──────────────────────────────────────────────────────

st.subheader("Register New Service")

add_config = st.checkbox("Add monitoring config now")

with st.form("register_service"):
    name = st.text_input("Service Name *")
    base_url = st.text_input("Base URL *", placeholder="https://example.com/health")
    owner_email = st.text_input("Owner Email")

    cron_expr = alert_email = None
    timeout_ms = expected_status = min_uptime = None

    if add_config:
        st.markdown("**Monitoring Config**")
        col1, col2 = st.columns(2)
        with col1:
            cron_expr = st.text_input("Cron Expression", value="*/5 * * * * *",
                                      help="e.g. */5 * * * * * = every 5 seconds")
            timeout_ms = st.number_input("Timeout (ms)", value=5000, min_value=100)
        with col2:
            expected_status = st.number_input("Expected Status Code", value=200)
            min_uptime = st.number_input("Min Uptime % (alert threshold)", value=95.0,
                                         min_value=0.0, max_value=100.0)
        alert_email = st.text_input("Alert Email")

    submitted = st.form_submit_button("Register", use_container_width=True)

if submitted:
    if not name or not base_url:
        st.error("Service name and base URL are required.")
    else:
        payload = {"name": name, "baseUrl": base_url, "ownerEmail": owner_email}
        if add_config and cron_expr:
            payload["monitoringConfig"] = {
                "cronExpr": cron_expr,
                "timeoutMs": int(timeout_ms),
                "expectedStatusCode": int(expected_status),
                "alertEmail": alert_email,
                "minUptimePct": float(min_uptime),
            }
        r = api.register_service(payload)
        if r.status_code == 201:
            st.success("Service registered successfully.")
            st.rerun()
        else:
            body = r.json()
            st.error(body.get("message", "Failed to register service."))

st.divider()

# ── Deregister service ────────────────────────────────────────────────────────

st.subheader("Deregister Service")
service_ids = [s.get("id") for s in services] if services else []
if service_ids:
    selected_id = st.selectbox("Select service to deregister", service_ids,
                               format_func=lambda i: next(
                                   (s["name"] for s in services if s["id"] == i), str(i)))
    if st.button("Deregister", type="primary"):
        r = api.deregister_service(selected_id)
        if r.status_code == 200:
            st.success("Service deregistered.")
            st.rerun()
        else:
            st.error("Failed to deregister service.")
else:
    st.info("No services available to deregister.")
