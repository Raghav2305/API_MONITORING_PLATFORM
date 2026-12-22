def service_options(services):
    """Keep IDs as widget values even when multiple accounts use the same name."""
    return {
        service["id"]: (
            f"{service['name']} · {service.get('ownerUsername') or 'Unassigned'} "
            f"(#{service['id']})"
        )
        for service in services
    }


def dashboard_label(entry):
    return f"{entry['serviceName']} (#{entry['serviceId']})"
