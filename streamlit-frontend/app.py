import streamlit as st
import api_client as api

st.set_page_config(
    page_title="API Monitor",
    page_icon="",
    layout="wide",
    initial_sidebar_state="expanded",
)

# ── Auth guard ────────────────────────────────────────────────────────────────

def show_login():
    st.title("API Health & Observability Platform")
    st.subheader("Sign in")

    with st.form("login_form"):
        username = st.text_input("Username")
        password = st.text_input("Password", type="password")
        submitted = st.form_submit_button("Login", use_container_width=True)

    if submitted:
        if not username or not password:
            st.error("Username and password are required.")
            return
        r = api.login(username, password)
        if r.status_code == 200:
            body = r.json()
            data = body.get("data", {})
            st.session_state["token"] = data.get("token")
            st.session_state["username"] = data.get("username")
            st.session_state["role"] = data.get("role")
            st.rerun()
        else:
            st.error("Invalid credentials.")


if "token" not in st.session_state:
    show_login()
    st.stop()

# ── Sidebar ───────────────────────────────────────────────────────────────────

with st.sidebar:
    st.markdown(f"**{st.session_state.get('username', '')}**")
    st.caption(st.session_state.get("role", ""))
    st.divider()
    if st.button("Logout", use_container_width=True):
        st.session_state.clear()
        st.rerun()

# ── Home redirect ─────────────────────────────────────────────────────────────

st.title("API Health & Observability Platform")
st.info("Use the sidebar to navigate between pages.")
