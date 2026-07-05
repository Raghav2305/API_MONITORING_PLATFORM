import streamlit as st
import api_client as api

st.set_page_config(
    page_title="API Monitor",
    page_icon="",
    layout="wide",
    initial_sidebar_state="expanded",
)

# ── Pre-login flows ───────────────────────────────────────────────────────────

def show_forgot_password():
    st.title("API Health & Observability Platform")
    st.subheader("Forgot Password")
    with st.form("forgot_form"):
        username = st.text_input("Username")
        submitted = st.form_submit_button("Send Reset Token", use_container_width=True)
    if submitted:
        if not username:
            st.error("Username is required.")
        else:
            api.forgot_password(username)
            st.success("If the username exists, a reset token has been sent.")
    if st.button("Back to Login"):
        del st.session_state["show_forgot"]
        st.rerun()


def show_reset_password():
    st.title("API Health & Observability Platform")
    st.subheader("Reset Password")
    with st.form("reset_form"):
        token = st.text_input("Reset Token")
        new_password = st.text_input("New Password", type="password")
        confirm_password = st.text_input("Confirm New Password", type="password")
        submitted = st.form_submit_button("Reset Password", use_container_width=True)
    if submitted:
        if not token or not new_password or not confirm_password:
            st.error("All fields are required.")
        elif new_password != confirm_password:
            st.error("Passwords do not match.")
        elif len(new_password) < 6:
            st.error("Password must be at least 6 characters.")
        else:
            r = api.reset_password(token, new_password)
            if r.status_code == 200:
                st.success("Password reset successfully. Please log in.")
                del st.session_state["show_reset"]
                st.rerun()
            else:
                body = r.json()
                st.error(body.get("message", "Invalid or expired token."))
    if st.button("Back to Login"):
        del st.session_state["show_reset"]
        st.rerun()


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
        else:
            r = api.login(username, password)
            if r.status_code == 200:
                body = r.json()
                data = body.get("data", {})
                st.session_state["token"] = data.get("accessToken")
                st.session_state["refresh_token"] = data.get("refreshToken")
                st.session_state["username"] = data.get("username")
                st.session_state["role"] = data.get("role")
                me = api.get_me()
                if me:
                    st.session_state["email"] = me.get("email")
                st.rerun()
            else:
                body = r.json()
                st.error(body.get("message", "Invalid credentials."))

    col1, col2 = st.columns(2)
    if col1.button("Forgot Password?"):
        st.session_state["show_forgot"] = True
        st.rerun()
    if col2.button("Have a reset token?"):
        st.session_state["show_reset"] = True
        st.rerun()


# ── Route pre-login screens ───────────────────────────────────────────────────

if "token" not in st.session_state:
    if st.session_state.get("show_forgot"):
        show_forgot_password()
    elif st.session_state.get("show_reset"):
        show_reset_password()
    else:
        show_login()
    st.stop()

# ── Sidebar ───────────────────────────────────────────────────────────────────

with st.sidebar:
    st.markdown(f"**{st.session_state.get('username', '')}**")
    st.caption(st.session_state.get("role", ""))
    st.divider()
    if st.button("Logout", use_container_width=True):
        api.logout(st.session_state.get("refresh_token", ""))
        st.session_state.clear()
        st.rerun()

# ── Home ──────────────────────────────────────────────────────────────────────

st.title("API Health & Observability Platform")
st.info("Use the sidebar to navigate between pages.")
