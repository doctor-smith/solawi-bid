"""Reproduce the two catalog migrations and the existing owner bootstrap."""
import copy
import json
from pathlib import Path
import sqlite3
import subprocess
import unittest

from domains import sql
from startup import CATALOG, MODULES, SQL, review, state


def key(i):
    return i.to_bytes(16, 'big')


class StartupTest(unittest.TestCase):
    def setUp(self):
        db = self.db = sqlite3.connect(':memory:')
        self.addCleanup(db.close)
        db.executescript("""
        CREATE TABLE migrations(id INTEGER PRIMARY KEY, migration_id INTEGER);
        CREATE TABLE users(id BLOB);
        CREATE TABLE roles(id BLOB, name TEXT);
        CREATE TABLE contexts(id BLOB, name TEXT, root_id BLOB, level INT, "left" INT, "right" INT);
        CREATE TABLE applications(id BLOB, name TEXT, default_context_id BLOB);
        CREATE TABLE modules(id BLOB, name TEXT, default_context_id BLOB, application_id BLOB, is_mandatory INT);
        CREATE TABLE user_role_context(id BLOB, user_id BLOB, role_id BLOB, context_id BLOB);
        CREATE TABLE organizations(context_id BLOB);
        INSERT INTO migrations VALUES (1, 123);
        INSERT INTO applications VALUES (2,'SHARE_MANAGEMENT', NULL),(3,'BANKING',NULL),(4,'DISTRIBUTION',NULL);
        INSERT INTO modules VALUES (8,'MANAGE_SEPA',NULL,3,1),(9,'MANAGE_DATEV',NULL,3,1);
        """)
        db.execute("INSERT INTO users VALUES (?)", (key(1),))
        db.execute("INSERT INTO roles VALUES (?, 'OWNER')", (key(2),))
        db.execute("INSERT INTO contexts VALUES (?, 'APPLICATION',NULL,0,0,15)", (key(3),))
        db.execute("INSERT INTO contexts VALUES (?, 'MANAGEMENT',?,1,1,10)", (key(4),key(3)))
        db.execute("INSERT INTO applications VALUES (1,'APPLICATION_MANAGEMENT',?)", (key(4),))
        for i, name in enumerate(sorted(MODULES)):
            db.execute("INSERT INTO modules VALUES (?,?,?,1,1)", (i+1,name,key(5+i)))
            db.execute("INSERT INTO contexts VALUES (?,?,?,2,?,?)", (key(5+i),name,key(3),2+i*2,3+i*2))
        self.grant(3)
        self.before = self.snapshot()
        db.executescript("""
        INSERT INTO migrations VALUES (2,1794778994025),(3,1794780961715);
        CREATE TABLE application_dependencies(application_id, required_application_id);
        INSERT INTO application_dependencies VALUES (2,3),(2,4);
        UPDATE modules SET is_mandatory=0 WHERE application_id=3;
        """)
        for i in range(4,9):
            self.grant(i)
        self.after = self.snapshot(True)

    def grant(self, i):
        self.db.execute("INSERT INTO user_role_context VALUES (?,?,?,?)", (key(i),key(1),key(2),key(i)))

    def snapshot(self, migrated=False):
        rows = []
        for query in (SQL.format(owner=key(1).hex().upper()) + (CATALOG if migrated else '')).split(';'):
            if query.strip():
                rows.extend('\t'.join(map(str, row)) for row in self.db.execute(query))
        return state(rows)

    def check(self, before, after):
        def counts(s):
            return dict(migrations=len(s['migration']), user_role_context=len(s['grant']), users=1)
        return review(before, after, counts(before), counts(after))

    def test_only_new_verified_rows_are_separate_from_ra004(self):
        added = self.check(self.before, self.after)
        self.assertEqual(len(added), 5)
        self.assertEqual(self.check(self.after, self.after), [])
        queries = [q for q in sql(added) if 'NOT IN' in q]
        self.assertEqual(len(queries), 1)
        self.db.create_function('SHA2', 2, lambda x, n: x)
        self.db.create_function('CONCAT_WS', -1, lambda sep, *args: sep.join(args))
        rows = self.db.execute(queries[0].replace(' AS BINARY)', ' AS BLOB)')).fetchall()
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0][2], ':'.join(key(i).hex().upper() for i in (3,1,2,3)))

    def test_reject_replacement_wrong_user_role_context_and_unknown_migration(self):
        for kind, row, field in [('grant',0,0), ('grant',1,1), ('grant',1,2), ('grant',1,3),
                                 ('migration',0,0), ('migration',1,1), ('banking',0,1)]:
            with self.subTest(kind=kind, row=row, field=field), self.assertRaises(ValueError):
                bad = copy.deepcopy(self.after)
                values = list(bad[kind][row])
                values[field] = '999'
                bad[kind][row] = tuple(values)
                self.check(self.before, bad)

    def test_reject_deleted_extra_missing_or_duplicate_rows(self):
        for kind in ('grant','migration','dependency','platform'):
            bad = copy.deepcopy(self.after)
            bad[kind].pop()
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                self.check(self.before, bad)
        bad = copy.deepcopy(self.after)
        bad['grant'].append(('FF', *bad['grant'][1][1:]))
        with self.assertRaises(ValueError):
            self.check(self.before, bad)
        with self.assertRaisesRegex(ValueError, 'users'):
            review(self.before, self.after, {'users': 1}, {'users': 2})

    def test_reject_same_names_in_wrong_tree_or_customer_context(self):
        for query in ("UPDATE contexts SET root_id=? WHERE name='MANAGEMENT'",
                      "INSERT INTO organizations VALUES (?)"):
            with self.subTest(query=query), self.assertRaises(ValueError):
                self.db.execute(query, (key(4),))
                bad = self.snapshot(True)
                self.db.execute("UPDATE contexts SET root_id=? WHERE name='MANAGEMENT'", (key(3),))
                self.check(bad, bad)

    def test_compose_owner_override_is_local(self):
        script = Path(__file__).with_name('clone.sh').read_text()
        expression = script.split('--arg owner "${clone_owner:-}" \'')[1].split("' >")[0]
        for login in ('', 'acceptance@example.invalid'):
            fixture = {'services': {'solawi-bid_backend': {'environment': {
                'APPLICATION_OWNER_USERNAME':'original', 'APPLICATION_OWNER_PASSWORD':'hash'}}}}
            result = subprocess.check_output(['jq','--arg','project','test','--arg','owner',login,expression],
                                             input=json.dumps(fixture),text=True)
            env = json.loads(result)['services']['solawi-bid_backend']['environment']
            self.assertEqual(env['APPLICATION_OWNER_USERNAME'], login or 'original')

    def test_runner_files_and_public_diagnostics(self):
        import sys
        import tempfile
        scripts = Path(__file__).parent
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for stage, snapshot in [('before', self.before), ('after', self.after)]:
                (root / stage).write_text(
                    f"migrations\t{len(snapshot['migration'])}\n"
                    f"user_role_context\t{len(snapshot['grant'])}\nusers\t1\n")
                (root / f'startup-{stage}').write_text(''.join(
                    '\t'.join((kind, *fields)) + '\n'
                    for kind, entries in snapshot.items() for fields in entries))
            result = subprocess.run([sys.executable, scripts/'startup.py', root],
                                    check=True, text=True, capture_output=True)
            self.assertEqual(result.stderr.strip(), 'Changed tables: migrations, user_role_context')
            self.assertEqual(result.stdout.splitlines(), self.check(self.before, self.after))
            added = root / 'startup-added'
            added.write_text(result.stdout)
            command = [sys.executable, scripts/'domains.py', 'sql']
            base = subprocess.check_output(command, text=True).splitlines()
            migrated = subprocess.check_output(command+[added], text=True).splitlines()
            self.assertEqual(len(base), len(migrated))
            self.assertEqual([q for q in migrated if q not in base],
                             [q for q in migrated if 'NOT IN' in q])
            self.assertEqual(sum('NOT IN' in q for q in migrated), 1)
