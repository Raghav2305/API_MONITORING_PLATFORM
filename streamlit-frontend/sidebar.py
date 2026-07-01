import streamlit as st


def show_sidebar():
    """Call at the top of every page to render auth guard + sidebar."""
    if "token" not in st.session_state:
        st.warning("Please log in.")
        st.stop()

    with st.sidebar:
        st.markdown(f"**{st.session_state.get('username', '')}**")
        st.caption(f"Role: {st.session_state.get('role', '')}")
        st.divider()
        if st.button("Logout", use_container_width=True):
            st.session_state.clear()
            st.rerun()
