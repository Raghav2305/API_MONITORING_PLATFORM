import streamlit as st
import pandas as pd
from datetime import datetime, timedelta
import api_client as api
from sidebar import show_sidebar

st.set_page_config(page_title="Reports", layout="wide")
show_sidebar()

is_admin = st.session_state.get("role") == "ADMIN"

st.title("Reports")

services = api.get_services()
if not services:
    st.info("No services registered yet.")
    st.stop()

service_map = {s["id"]: s["name"] for s in services}
selected_id = st.selectbox(
    "Select Service",
    options=list(service_map.keys()),
    format_func=lambda i: service_map[i],
)

st.divider()

# ── Generate report (admin only) ──────────────────────────────────────────────

if is_admin:
    st.subheader("Generate Report")

    col1, col2 = st.columns(2)
    with col1:
        from_date = st.date_input("From", value=datetime.now() - timedelta(days=1))
        from_time = st.time_input("From time", value=datetime.min.time())
    with col2:
        to_date = st.date_input("To", value=datetime.now())
        to_time = st.time_input("To time", value=datetime.now().time())

    if st.button("Generate CSV Report", type="primary"):
        from_dt = datetime.combine(from_date, from_time).strftime("%Y-%m-%dT%H:%M:%S")
        to_dt = datetime.combine(to_date, to_time).strftime("%Y-%m-%dT%H:%M:%S")

        with st.spinner("Generating report..."):
            r = api.generate_report(selected_id, from_dt, to_dt)

        if r.status_code == 200:
            data = r.json().get("data", {})
            st.success(f"Report generated — {data.get('rowCount', 0)} rows.")
            st.rerun()
        else:
            body = r.json()
            st.error(body.get("message", "Failed to generate report."))

    st.divider()

# ── Report history ────────────────────────────────────────────────────────────

st.subheader("Generated Reports")

reports = api.get_reports(selected_id)

if not reports:
    st.info("No reports generated yet for this service.")
    st.stop()

for rep in reports:
    with st.container():
        c1, c2, c3 = st.columns([3, 2, 1])
        with c1:
            st.markdown(f"**{rep.get('filename')}**")
            st.caption(f"Period: {rep.get('periodFrom')} → {rep.get('periodTo')}")
        with c2:
            st.metric("Rows", rep.get("rowCount", 0))
            st.caption(f"Generated: {rep.get('generatedAt')}")
        with c3:
            filename = rep.get("filename")
            r = api.download_report(filename)
            if r.status_code == 200:
                st.download_button(
                    label="Download",
                    data=r.content,
                    file_name=filename,
                    mime="text/csv",
                    key=f"dl_{rep.get('id')}",
                )
        st.divider()
