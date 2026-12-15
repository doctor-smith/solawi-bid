"""Read a consistent snapshot from stdin. Never write business values or per-row hashes."""
import hashlib
from pathlib import Path
import re
import sys

# Each projection is sorted on its unique id. NULL, empty and binary UUIDs stay distinct.
GROUPS = {
    "members": {
        "users": "id username status",
        "organizations": "id name root_id context_id",
        "user_profiles": "id user_id first_name last_name",
        "user_organization": "id userId organizationId",
    },
    "permissions": {
        "roles": "id name", "rights": "id name", "contexts": "id name root_id",
        "user_role_context": "id user_id role_id context_id",
        "role_right_contexts": "id role_id right_id context_id",
    },
    "shares": {
        "share_offers": "id share_type_id fiscal_year_id price pricing_type",
        "share_subscriptions": "id share_offer_id user_profile_id distribution_point_id number_of_shares price_per_share",
    },
    "auctions": {
        "auctions": "id name date type_id context_id",
        "organization_auctions": "id organization_id auction_id",
        "rounds": "id auction_id number state",
        "bidders": "id username number_of_shares",
        "bid_rounds": "id auction_id round_id bidder_id amount",
    },
    "contracts": {
        "share_status": "id name",
        "share_subscriptions": "id user_profile_id fiscal_year_id status_id status_updated_at ahc_authorized sepa_mandate_id",
    },
    "banking": {
        "bank_accounts": "id user_id iban bic account_holder is_active account_type",
        "sepa_collections": "id creditor_account_id creditor_identifier_id collection_key",
        "sepa_mandates": "id debtor_bank_account_id creditor_identifier_id mandate_reference status",
    },
    "sepa": {
        "sepa_payments": "id mandate_id collection_id amount execution_date sequence_type status end_to_end_id message_id",
        "sepa_payment_links": "id predecessor_id successor_id kind",
    },
}

# Require representative rows, including on protected snapshots. No empty green checks.
REQUIRED = {
    "members": ["user_profiles", "user_organization"],
    "permissions": ["user_role_context", "role_right_contexts"],
    "shares": ["share_subscriptions"],
    "auctions": ["bid_rounds"],
    "contracts": ["share_subscriptions"],
    "banking": ["bank_accounts", "sepa_mandates"],
    "sepa": ["sepa_payments", "sepa_payment_links"],
}

INVALID = {
    "members": "user_organization m LEFT JOIN users u ON u.id=m.userId LEFT JOIN organizations o ON o.id=m.organizationId WHERE u.id IS NULL OR o.id IS NULL",
    "permissions": "user_role_context x LEFT JOIN roles r ON r.id=x.role_id LEFT JOIN contexts c ON c.id=x.context_id WHERE r.id IS NULL OR c.id IS NULL",
    "shares": "share_subscriptions s LEFT JOIN share_offers o ON o.id=s.share_offer_id LEFT JOIN user_profiles p ON p.id=s.user_profile_id WHERE p.id IS NULL OR o.id IS NULL",
    "auctions": "bid_rounds b LEFT JOIN rounds r ON r.id=b.round_id LEFT JOIN bidders d ON d.id=b.bidder_id LEFT JOIN auctions a ON a.id=b.auction_id WHERE r.id IS NULL OR a.id IS NULL OR d.id IS NULL OR r.auction_id<>b.auction_id",
    "contracts": "share_subscriptions s LEFT JOIN share_status t ON t.id=s.status_id LEFT JOIN sepa_mandates m ON m.id=s.sepa_mandate_id WHERE t.id IS NULL OR (s.sepa_mandate_id IS NOT NULL AND m.id IS NULL)",
    "banking": "sepa_mandates m LEFT JOIN bank_accounts b ON b.id=m.debtor_bank_account_id WHERE b.id IS NULL",
    "sepa": "sepa_payment_links l LEFT JOIN sepa_payments p ON p.id=l.predecessor_id LEFT JOIN sepa_payments s ON s.id=l.successor_id WHERE p.id IS NULL OR s.id IS NULL OR p.id=s.id",
}


def sql(verified_additions=()):
    # RA-004 checks preservation of every original assignment. Only startup.py
    # can authorize new rows, after comparing all old IDs and complete tuples.
    if len(verified_additions) > 5 or any(not re.fullmatch('[A-F0-9]{32}', i) for i in verified_additions):
        raise ValueError("Invalid verified assignments")
    yield "START TRANSACTION WITH CONSISTENT SNAPSHOT, READ ONLY;"
    for domain, tables in GROUPS.items():
        for table, columns in tables.items():
            cells = ",".join(f"IFNULL(HEX(CAST(`{c}` AS BINARY)),'-')" for c in columns.split())
            predicate = ""
            if table == "user_role_context" and verified_additions:
                ids = ",".join(f"'{i}'" for i in verified_additions)
                predicate = f" WHERE HEX(id) NOT IN ({ids})"
            yield f"SELECT '{domain}', '{table}', SHA2(CONCAT_WS(':',{cells}),256) FROM `{table}`{predicate} ORDER BY id;"
        yield f"SELECT '{domain}', 'invalid', COUNT(*) FROM {INVALID[domain]};"
    yield "SELECT 'sepa','invalid',COUNT(*) FROM sepa_payments p LEFT JOIN sepa_mandates m ON p.mandate_id=m.id LEFT JOIN sepa_collections c ON p.collection_id=c.id WHERE m.id IS NULL OR c.id IS NULL;"
    yield "COMMIT;"


def summarize(rows):
    hashes = {d: hashlib.sha256() for d in GROUPS}
    seen = {d: set() for d in GROUPS}
    invalid = {d: [] for d in GROUPS}
    for line in rows:
        domain, table, value = line.rstrip().split("\t")
        if table == "invalid":
            invalid[domain].append(int(value))
        else:
            if table not in GROUPS[domain] or len(value) != 64:
                raise ValueError("Invalid snapshot result")
            seen[domain].add(table)
            hashes[domain].update(f"{table}:{value}\n".encode())
    for domain, digest in hashes.items():
        if len(invalid[domain]) != (2 if domain == "sepa" else 1):
            raise ValueError("Incomplete snapshot")
        ready = set(REQUIRED[domain]) <= seen[domain]
        yield f"{domain} {digest.hexdigest()} {sum(invalid[domain])} {int(ready)}"


if __name__ == "__main__":
    additions = Path(sys.argv[2]).read_text().splitlines() if len(sys.argv) == 3 else ()
    for result in sql(additions) if sys.argv[1] == "sql" else summarize(sys.stdin):
        print(result)
