import unittest

from service_labels import dashboard_label, service_options


class ServiceLabelTests(unittest.TestCase):
    def test_accounts_with_matching_names_have_distinct_options(self):
        services = [
            {"id": 1, "name": "checkout", "ownerUsername": "alice"},
            {"id": 2, "name": "checkout", "ownerUsername": "bob"},
            {"id": 3, "name": "checkout", "ownerUsername": None},
        ]
        self.assertEqual(service_options(services), {
            1: "checkout · alice (#1)",
            2: "checkout · bob (#2)",
            3: "checkout · Unassigned (#3)",
        })

    def test_chart_categories_are_unique_for_equal_names(self):
        labels = {dashboard_label({"serviceName": "checkout", "serviceId": i}) for i in (1, 2)}
        self.assertEqual(len(labels), 2)
