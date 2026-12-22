import streamlit as st
import pandas as pd
import api_client as api
from sidebar import show_sidebar
from service_labels import service_options

st.set_page_config(page_title="Alerts", layout="wide")
show_sidebar()

is_admin = st.session_state.get("role") == "ADMIN"

st.title("Alerts")

services = api.get_services()
if not services:
    st.info("No services registered yet.")
    st.stop()

service_map = service_options(services)
selected_id = st.selectbox(
    "Select Service",
    options=list(service_map.keys()),
    format_func=lambda i: service_map[i],
)

filter_col, _ = st.columns([2, 4])
with filter_col:
    filter_opt = st.radio("Show", ["All", "Active only", "Resolved only"], horizontal=True)

resolved_filter = None
if filter_opt == "Active only":
    resolved_filter = False
elif filter_opt == "Resolved only":
    resolved_filter = True

st.divider()

alerts = api.get_alerts(selected_id, resolved=resolved_filter)

if not alerts:
    st.info("No alerts found for this service.")
    st.stop()

# ── Active alert banner ───────────────────────────────────────────────────────

active = [a for a in alerts if not a.get("resolved")]
if active:
    st.error(f"{len(active)} active alert(s) — service requires attention.")

# ── Alerts table ──────────────────────────────────────────────────────────────

rows = [{
    "ID": a.get("id"),
    "Type": a.get("alertType"),
    "Triggered At": a.get("triggeredAt"),
    "Resolved At": a.get("resolvedAt") or "—",
    "Notified Email": a.get("notifiedEmail") or "—",
    "Resolved": a.get("resolved"),
} for a in alerts]

df = pd.DataFrame(rows)

def highlight_row(row):
    if not row["Resolved"]:
        return ["background-color: #3d1a1a"] * len(row)
    return [""] * len(row)

st.dataframe(
    df.style.apply(highlight_row, axis=1),
    use_container_width=True,
    hide_index=True,
)

# ── Manual resolve (admin only) ───────────────────────────────────────────────

if is_admin and active:
    st.divider()
    st.subheader("Resolve Alert")
    active_ids = [a["id"] for a in active]
    alert_id = st.selectbox(
        "Select alert to resolve",
        options=active_ids,
        format_func=lambda i: f"Alert #{i} — {next(a['alertType'] for a in active if a['id'] == i)}",
    )
    if st.button("Mark as Resolved", type="primary"):
        r = api.resolve_alert(alert_id)
        if r.status_code == 200:
            st.success(f"Alert #{alert_id} resolved.")
            st.rerun()
        else:
            st.error("Failed to resolve alert.")
