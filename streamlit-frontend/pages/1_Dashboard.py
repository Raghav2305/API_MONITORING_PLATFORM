import streamlit as st
import pandas as pd
import plotly.express as px
import api_client as api
from sidebar import show_sidebar
from service_labels import dashboard_label

st.set_page_config(page_title="Dashboard", layout="wide")
show_sidebar()

st.title("Dashboard")

col_refresh, _ = st.columns([1, 5])
with col_refresh:
    if st.button("Refresh"):
        st.rerun()

# ── Fetch ─────────────────────────────────────────────────────────────────────

services = api.get_dashboard()

if not services:
    st.info("No active services found. Register a service to get started.")
    st.stop()

# ── Summary cards ─────────────────────────────────────────────────────────────

total = len(services)
up = sum(1 for s in services if s.get("latestStatus") == "UP")
down = sum(1 for s in services if s.get("latestStatus") == "DOWN")
degraded = sum(1 for s in services if s.get("latestStatus") == "DEGRADED")

c1, c2, c3, c4 = st.columns(4)
c1.metric("Total Services", total)
c2.metric("UP", up, delta=None)
c3.metric("DOWN", down, delta=None)
c4.metric("DEGRADED", degraded, delta=None)

st.divider()

# ── Services table ────────────────────────────────────────────────────────────

STATUS_COLOR = {"UP": "green", "DOWN": "red", "DEGRADED": "orange"}

def color_status(val):
    color = STATUS_COLOR.get(val, "gray")
    return f"color: {color}; font-weight: bold"

rows = []
for s in services:
    rows.append({
        "Service ID": s.get("serviceId"),
        "Name": s.get("serviceName"),
        "Status": s.get("latestStatus") or "—",
        "Last Checked": s.get("lastCheckedAt", "—"),
        "Uptime (24h) %": round(s.get("uptimePct", 0), 2),
        "Avg Response (ms)": round(s.get("avgResponseMs"), 0) if s.get("avgResponseMs") else "—",
    })

df = pd.DataFrame(rows)
st.dataframe(
    df.style.applymap(color_status, subset=["Status"]),
    use_container_width=True,
    hide_index=True,
)

st.divider()

# ── Uptime bar chart ──────────────────────────────────────────────────────────

st.subheader("Uptime % per Service (last 24h)")

chart_data = [{"Name": dashboard_label(s), "Uptime %": round(s.get("uptimePct", 0), 2)} for s in services]
fig = px.bar(
    pd.DataFrame(chart_data),
    x="Name",
    y="Uptime %",
    range_y=[0, 100],
    color="Uptime %",
    color_continuous_scale=["red", "orange", "green"],
    text_auto=True,
)
fig.update_layout(coloraxis_showscale=False, plot_bgcolor="rgba(0,0,0,0)")
st.plotly_chart(fig, use_container_width=True)
