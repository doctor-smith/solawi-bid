"""Review changes on the signed production clone. Never print data or row counts."""
from collections import Counter, defaultdict
from pathlib import Path
import re
import sys

MIGRATIONS = {"1794778994025", "1794780961715"}
MODULES = {"APPLICATION_USER_MANAGEMENT", "FINANCIAL_TOOLING",
           "ORGANIZATION_MANAGEMENT", "TECHNICAL_APPLICATION_MANAGEMENT"}

# Resolve the configured owner's existing APPLICATION grant and the application's
# actual default contexts. Names alone cannot distinguish tenant contexts.
SQL = """
SELECT 'migration', HEX(id), migration_id FROM migrations;
SELECT 'grant', HEX(id), HEX(user_id), HEX(role_id), HEX(context_id) FROM user_role_context;
SELECT 'platform', HEX(u.id), HEX(r.id), HEX(root.id), HEX(m.id), mo.name, HEX(c.id)
FROM users u
JOIN user_role_context g ON g.user_id=u.id
JOIN roles r ON r.id=g.role_id AND r.name='OWNER'
JOIN contexts root ON root.id=g.context_id AND root.name='APPLICATION' AND root.`level`=0
JOIN applications a ON a.name='APPLICATION_MANAGEMENT'
JOIN contexts m ON m.id=a.default_context_id AND m.name='MANAGEMENT'
 AND m.root_id=root.id AND m.`level`=1 AND m.`left`>root.`left` AND m.`right`<root.`right`
JOIN modules mo ON mo.application_id=a.id
JOIN contexts c ON c.id=mo.default_context_id AND c.name=mo.name
 AND c.root_id=root.id AND c.`level`=2 AND c.`left`>m.`left` AND c.`right`<m.`right`
WHERE HEX(u.id)='{owner}' AND NOT EXISTS (
 SELECT 1 FROM organizations o WHERE o.context_id IN (root.id,m.id,c.id)
);
"""
CATALOG = """
SELECT 'dependency', b.name FROM application_dependencies d
JOIN applications a ON a.id=d.application_id JOIN applications b ON b.id=d.required_application_id
WHERE a.name='SHARE_MANAGEMENT';
SELECT 'banking', m.name, CAST(m.is_mandatory AS UNSIGNED)
FROM modules m JOIN applications a ON a.id=m.application_id
WHERE a.name='BANKING' AND m.name IN ('MANAGE_SEPA','MANAGE_DATEV');
"""


def require(ok, message):
    if not ok:
        raise ValueError(message)


def state(lines):
    rows = defaultdict(list)
    for line in lines:
        kind, *fields = line.rstrip('\n').split('\t')
        rows[kind].append(tuple(fields))
    return rows


def review(before, after, old, new):
    # Check every existing table, including the two with approved insertions.
    for table in sorted(old.keys() | new.keys()):
        if table not in ('migrations', 'user_role_context'):
            require(old.get(table) == new.get(table), f'Unexpected row count change in {table}')
    for kind, table in [('migration', 'migrations'), ('grant', 'user_role_context')]:
        for snapshot, counts in [(before, old), (after, new)]:
            entries = snapshot[kind]
            require(len(entries) == counts[table] == len({row[0] for row in entries}),
                    f'Incomplete snapshot of {table}')
        require(set(before[kind]) <= set(after[kind]), f'Updated or removed row in {table}')

    expected = Counter(row[1] for row in before['migration'])
    for mid in MIGRATIONS:
        expected[mid] = 1
    require(Counter(row[1] for row in after['migration']) == expected,
            'Unexpected migration history in migrations')
    require({('BANKING',), ('DISTRIBUTION',)} <= set(after['dependency']),
            'Missing application_dependencies for SHARE_MANAGEMENT')
    require(sorted(after['banking']) == [('MANAGE_DATEV', '0'), ('MANAGE_SEPA', '0')],
            'Unexpected BANKING module flags')

    platform = before['platform']
    require(len(platform) == len(MODULES) and {row[4] for row in platform} == MODULES
            and len({row[:4] for row in platform}) == 1
            and sorted(platform) == sorted(after['platform']), 'Invalid platform owner or contexts')
    user, role, root, management, _, _ = platform[0]
    targets = {management} | {row[5] for row in platform}
    require(len(targets) == 5 and root not in targets, 'Ambiguous management contexts')
    grants = Counter(row[1:] for row in before['grant'])
    for context in targets:
        grants[user, role, context] = 1
    require(Counter(row[1:] for row in after['grant']) == grants,
            'Unexpected user_role_context assignments')
    return sorted(row[0] for row in set(after['grant']) - set(before['grant']))


def main(directory):
    def counts(name):
        return {table: int(count) for table, count in
                (line.split('\t') for line in (directory / name).read_text().splitlines())}

    old, new = counts('before'), counts('after')
    changed = sorted(k for k in old.keys() | new.keys() if old.get(k) != new.get(k))
    if changed:
        print('Changed tables: ' + ', '.join(changed), file=sys.stderr)
    added = review(state((directory / 'startup-before').read_text().splitlines()),
                   state((directory / 'startup-after').read_text().splitlines()), old, new)
    for identifier in added:
        require(re.fullmatch('[A-F0-9]{32}', identifier), 'Invalid assignment ID')
        print(identifier)


if __name__ == '__main__':
    if sys.argv[1] == 'sql':
        owner = sys.argv[2]
        require(re.fullmatch('[A-F0-9]{32}|[A-F0-9]{72}', owner), 'Invalid clone identity')
        print(SQL.format(owner=owner))
        if sys.argv[3] == 'after':
            print(CATALOG)
    else:
        main(Path(sys.argv[1]))
