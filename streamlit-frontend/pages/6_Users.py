import streamlit as st
import api_client as api
from sidebar import show_sidebar

st.set_page_config(page_title="User Management", layout="wide")
show_sidebar()

if st.session_state.get("role") != "ADMIN":
    st.error("Access denied. ADMIN role required.")
    st.stop()

st.title("User Management")

# ── User list ─────────────────────────────────────────────────────────────────
st.subheader("All Users")
users = api.get_users()

if users:
    current_username = st.session_state.get("username")
    for u in users:
        col1, col2, col3, col4, col5 = st.columns([2, 2, 2, 1, 1])
        col1.write(u.get("username"))
        col2.write(u.get("email") or "—")
        col3.write(u.get("role"))
        col4.write("Active" if u.get("active") else "Inactive")
        if u.get("username") != current_username and u.get("active"):
            if col5.button("Deactivate", key=f"deactivate_{u['id']}"):
                r = api.deactivate_user(u["id"])
                if r.status_code == 200:
                    st.success(f"User '{u['username']}' deactivated.")
                    st.rerun()
                else:
                    st.error("Failed to deactivate user.")
        else:
            col5.write("—")
else:
    st.info("No users found.")

st.divider()

# ── Create user ───────────────────────────────────────────────────────────────
st.subheader("Create New User")
with st.form("create_user"):
    username = st.text_input("Username")
    email = st.text_input("Email")
    password = st.text_input("Password", type="password")
    role = st.selectbox("Role", ["ADMIN", "VIEWER"])
    submitted = st.form_submit_button("Create User", type="primary")

if submitted:
    if not username or not password:
        st.error("Username and password are required.")
    else:
        r = api.create_user(username, password, role, email)
        if r.status_code == 200:
            st.success(f"User '{username}' created successfully.")
            st.rerun()
        else:
            body = r.json()
            st.error(body.get("message", "Failed to create user."))
