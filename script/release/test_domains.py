import hashlib
import sqlite3
import unittest

from domains import GROUPS, sql, summarize


class SnapshotDomainTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(':memory:')
        self.addCleanup(self.db.close)
        self.db.create_function('SHA2', 2, lambda x, n: hashlib.sha256(x.encode()).hexdigest())
        self.db.create_function('CONCAT_WS', -1, lambda sep, *args: sep.join(args))
        tables = {}
        for group in GROUPS.values():
            for table, columns in group.items():
                tables.setdefault(table, set()).update(columns.split())
        for table, columns in tables.items():
            names = ','.join(f"`{c}`" for c in sorted(columns))
            self.db.execute(f'CREATE TABLE {table} ({names})')
            self.db.execute(f"INSERT INTO {table} VALUES ({','.join('1' for _ in columns)})")
        self.db.execute('UPDATE sepa_payment_links SET successor_id=2')
        self.db.execute('INSERT INTO sepa_payments (id, mandate_id, collection_id) VALUES (2,1,1)')

    def results(self):
        def rows():
            for query in sql():
                if query.startswith('SELECT'):
                    for row in self.db.execute(query.replace(' AS BINARY)', ' AS BLOB)')):
                        yield '\t'.join(map(str, row))
        return {domain: (digest, int(errors), int(ready))
                for domain, digest, errors, ready in map(str.split, summarize(rows()))}

    def test_same_count_mutations_change_fingerprints(self):
        initial = self.results()
        self.assertTrue(all(v[1:] == (0, 1) for v in initial.values()))
        for domain, table, column in (
            ('members', 'user_profiles', 'first_name'),
            ('permissions', 'role_right_contexts', 'right_id'),
            ('shares', 'share_subscriptions', 'number_of_shares'),
            ('auctions', 'bid_rounds', 'amount'),
            ('contracts', 'share_subscriptions', 'status_id'),
            ('banking', 'bank_accounts', 'iban'),
            ('sepa', 'sepa_payment_links', 'kind'),
        ):
            with self.subTest(domain=domain):
                self.db.execute(f'UPDATE {table} SET {column}=42')
                self.assertNotEqual(initial[domain][0], self.results()[domain][0])

    def test_missing_data_and_broken_links(self):
        self.db.execute('DELETE FROM bid_rounds')
        self.db.execute('UPDATE sepa_payment_links SET successor_id=predecessor_id')
        result = self.results()
        self.assertEqual(0, result['auctions'][2])
        self.assertEqual(1, result['sepa'][1])

    def test_truncated_result_is_not_accepted(self):
        with self.assertRaises(ValueError):
            list(summarize([]))
