import streamlit as st
import api_client as api
from sidebar import show_sidebar

st.set_page_config(page_title="Profile", layout="wide")
show_sidebar()

st.title("Profile")

st.subheader("Account Details")
st.write(f"**Username:** {st.session_state.get('username')}")
st.write(f"**Email:** {st.session_state.get('email') or '—'}")
st.write(f"**Role:** {st.session_state.get('role')}")

st.divider()

st.subheader("Change Password")
with st.form("change_password"):
    current_password = st.text_input("Current Password", type="password")
    new_password = st.text_input("New Password", type="password")
    confirm_password = st.text_input("Confirm New Password", type="password")
    submitted = st.form_submit_button("Update Password", type="primary")

if submitted:
    if not current_password or not new_password or not confirm_password:
        st.error("All fields are required.")
    elif new_password != confirm_password:
        st.error("New passwords do not match.")
    elif len(new_password) < 6:
        st.error("New password must be at least 6 characters.")
    else:
        r = api.change_password(current_password, new_password)
        if r.status_code == 200:
            st.success("Password changed successfully. Please log in again.")
            st.session_state.clear()
            st.rerun()
        else:
            body = r.json()
            st.error(body.get("message", "Failed to change password."))
