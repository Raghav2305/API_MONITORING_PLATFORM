import streamlit as st
import pandas as pd
import plotly.express as px
import api_client as api
from sidebar import show_sidebar
from service_labels import service_options

st.set_page_config(page_title="Health Checks", layout="wide")
show_sidebar()

st.title("Health Checks")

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

st.divider()

# ── Latest status ─────────────────────────────────────────────────────────────

latest = api.get_latest_check(selected_id)

if latest:
    status = latest.get("status", "UNKNOWN")
    color = {"UP": "green", "DOWN": "red", "DEGRADED": "orange"}.get(status, "gray")

    c1, c2, c3 = st.columns(3)
    c1.markdown(f"**Status:** <span style='color:{color}; font-weight:bold'>{status}</span>",
                unsafe_allow_html=True)
    c2.metric("Response Time", f"{latest.get('responseTimeMs', '—')} ms")
    c3.metric("HTTP Status", latest.get("httpStatus", "—"))
    st.caption(f"Last checked: {latest.get('checkedAt', '—')}")
else:
    st.info("No health check results yet for this service.")

st.divider()

# ── History chart ─────────────────────────────────────────────────────────────

st.subheader("Response Time History")

page = st.session_state.get(f"hc_page_{selected_id}", 0)
history = api.get_check_history(selected_id, page=page, size=50)

if history:
    df = pd.DataFrame(history)
    df["checkedAt"] = pd.to_datetime(df["checkedAt"])
    df = df.sort_values("checkedAt")

    color_map = {"UP": "green", "DOWN": "red", "DEGRADED": "orange"}

    fig = px.line(
        df,
        x="checkedAt",
        y="responseTimeMs",
        color="status",
        color_discrete_map=color_map,
        markers=True,
        labels={"checkedAt": "Time", "responseTimeMs": "Response Time (ms)", "status": "Status"},
    )
    fig.update_layout(plot_bgcolor="rgba(0,0,0,0)", xaxis_title="Time", yaxis_title="Response Time (ms)")
    st.plotly_chart(fig, use_container_width=True)

    # ── History table ─────────────────────────────────────────────────────────

    st.subheader("Check History")
    display_df = df[["checkedAt", "status", "responseTimeMs", "httpStatus"]].copy()
    display_df.columns = ["Checked At", "Status", "Response Time (ms)", "HTTP Status"]
    display_df = display_df.sort_values("Checked At", ascending=False)

    def color_status(val):
        color = {"UP": "green", "DOWN": "red", "DEGRADED": "orange"}.get(val, "gray")
        return f"color: {color}; font-weight: bold"

    st.dataframe(
        display_df.style.applymap(color_status, subset=["Status"]),
        use_container_width=True,
        hide_index=True,
    )

    col_prev, col_info, col_next = st.columns([1, 2, 1])
    with col_prev:
        if page > 0:
            if st.button("← Previous"):
                st.session_state[f"hc_page_{selected_id}"] = page - 1
                st.rerun()
    with col_info:
        st.caption(f"Page {page + 1} · showing up to 50 results")
    with col_next:
        if len(history) == 50:
            if st.button("Next →"):
                st.session_state[f"hc_page_{selected_id}"] = page + 1
                st.rerun()
else:
    st.info("No history available yet.")
