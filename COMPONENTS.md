# Component licences

Copyright 2024 Dr. Florian Schmidt. Preserve the notices of all contributors.

## Default for this release

The combined Solawi Bid program and new original project material are offered
under [GNU AGPL version 3 only](LICENSE) unless expressly licensed otherwise.
This default includes new code, scripts, tests, documentation and configuration
in every directory, including E2E, CI, deployment and infrastructure. A file's
location or an earlier Apache contribution does not license later additions
under Apache. The [section 7(b) term](ATTRIBUTION.md) has its own narrower
scope. It does not apply to third-party material or automatically to new work.

## Material retained under Apache-2.0

Previously granted rights remain in force. Material contributed under
[Apache License 2.0](LICENSES/Apache-2.0.txt) retains those terms wherever it
survives, including after moves, reformatting or integration into a larger
work. This includes contributions from Kai Knöpfle (Joystick01 and
kknoepfle-exxeta) and aiinhuu (ainhu), and previously licensed project material.
In mixed files, the default applies to new original project contributions.
It does not replace the licence on the underlying material. There is no
blanket Apache grant for the entire mixed file or for future revisions.

Preserve applicable copyright, patent, trademark, attribution and NOTICE
information. Distribute the Apache licence and prominently mark modified
files as changed. Include required build and installation scripts in the
Corresponding Source even when separately licensed. Other components retain
their own terms, including those in [third-party notices](THIRD_PARTY_NOTICES.md).

## Unchanged Apache versions

Among the files in the line index below, the following nine match their
[pre-transition copies](https://github.com/doctor-smith/solawi-bid/tree/fed7a8226fac6b71ca646d84925677aaa5e880ed)
byte for byte. Existing Apache rights cover those complete versions, subject
to any separately licensed contents. Check the Git blob before relying on
an exact match. Other earlier grants remain effective even if omitted here.

| Path | Git blob of the Apache version |
|---|---|
| `.github/actions/push-docker/action.yml` | `6d7cdeb91405161f0ed92efb3dcf3683f25601c9` |
| `.github/workflows/deploy_d_temp_test.yml` | `4ff9cf5cad93fb2a094d72d709c18a8c08ede675` |
| `.github/workflows/install-server.yml` | `fb5e515c7ca81af4a708c96b75c24c2680387f83` |
| `infrastructure/ansible/deploy-application.requirements.yml` | `2a37ee0523e6bd4af5294ba1a9a0a2d4ead20e69` |
| `infrastructure/ansible/install-server.requirements.yml` | `c8e1e6a2528e3bf0044e2ad34faa8a754ad91548` |
| `infrastructure/apache/httpd.conf` | `2a353fd8baf915c36aa01d1b1375adc938031d63` |
| `infrastructure/database/setup.sql` | `9a7e3690d056f1c668b608835bae33a09877b06d` |
| `solawi-bid-frontend/src/main/resources/config.json` | `2da57eb78efd64b6c2947b710a37383a528b3b72` |
| `solawi-bid-frontend/src/main/resources/config.json.template` | `aaaee2b4f86375b6e6740a07c5e0e861e89ddbcc` |

## Apache contribution index

Line numbers refer **only** to [revision 0204c474](https://github.com/doctor-smith/solawi-bid/tree/0204c4740f302a79a3c8ac4f22f76178bea6fdf4).
The tables identify where to find retained Apache contributions. Each file
link opens the first listed line. Each commit link shows the historical
change. The source material determines the licence, not the line number.

The index uses `git blame -w 0204c474 -- <path>` and the author aliases above.
It records the last non-whitespace edit, including comments, blank lines and
common syntax. It neither claims exclusive authorship nor determines whether
a line is copyrightable. It can miss earlier work, copies and subsequent
adaptations. For example, aiinhuu also edited the frontend port and JSON
template in [7d47afc0](https://github.com/doctor-smith/solawi-bid/commit/7d47afc0)
and [3b649859](https://github.com/doctor-smith/solawi-bid/commit/3b649859).
The operational guide in README.md has contributions from Kai, even after
the licensing section was revised.

When editing or moving these files, compare the affected blocks with the
linked history. Preserve notices for surviving material. Record new provenance
against a fixed revision without changing what the earlier line references
mean. A replacement must be independently authored to rely on the default
alone for that replacement.

### Kai Knöpfle

| File at the reference revision | Lines | Source commit |
|---|---|---|
| [`.dockerignore`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.dockerignore#L1) | 1–3, 5, 7–8 | [`f763e836`](https://github.com/doctor-smith/solawi-bid/commit/f763e83691b442a0930afae1a18713a9ce2eec5f) |
| [`.github/actions/build-docker/action.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/actions/build-docker/action.yml#L1) | 1–14, 18–22, 26–30, 32–38, 40–48, 63, 110–113, 115–116, 120–129 | [`f763e836`](https://github.com/doctor-smith/solawi-bid/commit/f763e83691b442a0930afae1a18713a9ce2eec5f) |
| [`.github/actions/build-docker/action.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/actions/build-docker/action.yml#L24) | 24, 49 | [`79a70ed2`](https://github.com/doctor-smith/solawi-bid/commit/79a70ed213cc662cfc1dc83325ea2495a39f636a) |
| [`.github/actions/build-docker/action.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/actions/build-docker/action.yml#L31) | 31, 68, 75 | [`85e6d25e`](https://github.com/doctor-smith/solawi-bid/commit/85e6d25e126ac8e55fff507f7fd6c872f0daec1a) |
| [`.github/actions/deploy-application/action.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/actions/deploy-application/action.yml#L1) | 1–4, 8–49, 59–63, 65–66, 69, 72–75, 91, 93–94, 106 | [`67336565`](https://github.com/doctor-smith/solawi-bid/commit/67336565d2189ba425d1a997f925f6070872eb41) |
| [`.github/actions/push-docker/action.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/actions/push-docker/action.yml#L1) | 1–46 | [`f763e836`](https://github.com/doctor-smith/solawi-bid/commit/f763e83691b442a0930afae1a18713a9ce2eec5f) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L6) | 6, 9–12, 344, 356, 381, 621, 624, 647, 650, 696 | [`62ebf214`](https://github.com/doctor-smith/solawi-bid/commit/62ebf214eff2c76193c1334a45073c714b0f0674) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L8) | 8, 18, 24, 339–342, 345, 353–355, 357–358, 360–361, 364–367, 369–370, 378–380, 382–383, 385, 449, 455, 466–467, 498, 652, 698–699 | [`f763e836`](https://github.com/doctor-smith/solawi-bid/commit/f763e83691b442a0930afae1a18713a9ce2eec5f) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L822) | 822, 849, 851–852, 863–864, 868–870, 879, 883, 888–890, 892, 894–895, 900–903 | [`79a70ed2`](https://github.com/doctor-smith/solawi-bid/commit/79a70ed213cc662cfc1dc83325ea2495a39f636a) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L871) | 871, 875 | [`d649a03f`](https://github.com/doctor-smith/solawi-bid/commit/d649a03fe98ff301e8a36ddd0d345dbc5832a42a) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L872) | 872–874, 876–878, 880–882 | [`f85ab354`](https://github.com/doctor-smith/solawi-bid/commit/f85ab354b117b43bbcb7845e0298f450914951b0) |
| [`.github/workflows/deploy_d_temp_test.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/deploy_d_temp_test.yml#L1) | 1–14, 17–21, 23–25 | [`67336565`](https://github.com/doctor-smith/solawi-bid/commit/67336565d2189ba425d1a997f925f6070872eb41) |
| [`.github/workflows/install-server.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/install-server.yml#L1) | 1–11, 16–23, 25 | [`f2657a96`](https://github.com/doctor-smith/solawi-bid/commit/f2657a9659cde9cb5a0770123a1d117e53c932a7) |
| [`.github/workflows/install-server.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/install-server.yml#L12) | 12–15, 24 | [`8ee28f73`](https://github.com/doctor-smith/solawi-bid/commit/8ee28f736561ee95ba1769192c7c7886eed0f03c) |
| [`README.md`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/README.md#L156) | 156–190 | [`2ed1fcb1`](https://github.com/doctor-smith/solawi-bid/commit/2ed1fcb183d3a034e929c4dddb6cab98c6d78070) |
| [`README.md`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/README.md#L191) | 191–219 | [`0e055e1d`](https://github.com/doctor-smith/solawi-bid/commit/0e055e1dcaf8c2ff2ada8bbaceb9f8d25b076aa0) |
| [`docker-compose.e2e.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/docker-compose.e2e.yml#L1) | 1–3, 5, 13, 15–20, 22, 38–53, 55–65 | [`f763e836`](https://github.com/doctor-smith/solawi-bid/commit/f763e83691b442a0930afae1a18713a9ce2eec5f) |
| [`docker-compose.e2e.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/docker-compose.e2e.yml#L6) | 6–12, 14, 23 | [`f85ab354`](https://github.com/doctor-smith/solawi-bid/commit/f85ab354b117b43bbcb7845e0298f450914951b0) |
| [`docker-compose.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/docker-compose.yml#L2) | 2, 55, 57, 60, 63–68 | [`7684a633`](https://github.com/doctor-smith/solawi-bid/commit/7684a633a7fe569c4f824635c1ec0cb64b57fb96) |
| [`docker-compose.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/docker-compose.yml#L6) | 6–7, 9–10, 13, 15, 17, 21–28, 34–35, 37–38, 40–44, 47–54, 74–77 | [`48f1c01e`](https://github.com/doctor-smith/solawi-bid/commit/48f1c01e9dbcf68af92515215306a6873a1d5f75) |
| [`docker-compose.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/docker-compose.yml#L16) | 16 | [`1d9c264d`](https://github.com/doctor-smith/solawi-bid/commit/1d9c264d02f636a051f31a8c5622994b6bb496ff) |
| [`docker-compose.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/docker-compose.yml#L56) | 56, 69–73 | [`f763e836`](https://github.com/doctor-smith/solawi-bid/commit/f763e83691b442a0930afae1a18713a9ce2eec5f) |
| [`infrastructure/ansible/deploy-application.requirements.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.requirements.yml#L1) | 1–2 | [`08e9672c`](https://github.com/doctor-smith/solawi-bid/commit/08e9672c1f18b45858963ba6f0a6c36c8e764f9b) |
| [`infrastructure/ansible/deploy-application.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.yml#L1) | 1, 63–66, 68, 70–71, 84, 86, 88, 96–97, 106–107, 111, 114, 116, 118, 120, 132, 155–157, 172, 175, 177–180, 184, 186–192, 209, 237, 239, 246, 248–253, 256–259, 262–263, 265, 268–270 | [`67336565`](https://github.com/doctor-smith/solawi-bid/commit/67336565d2189ba425d1a997f925f6070872eb41) |
| [`infrastructure/ansible/deploy-application.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.yml#L2) | 2–3, 15, 69, 72–74, 85, 95, 98–99, 102, 104, 108–110, 112–113, 119 | [`08e9672c`](https://github.com/doctor-smith/solawi-bid/commit/08e9672c1f18b45858963ba6f0a6c36c8e764f9b) |
| [`infrastructure/ansible/deploy-application.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.yml#L103) | 103 | [`d649a03f`](https://github.com/doctor-smith/solawi-bid/commit/d649a03fe98ff301e8a36ddd0d345dbc5832a42a) |
| [`infrastructure/ansible/deploy-application.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.yml#L133) | 133, 154, 164, 166, 171, 211, 232, 261 | [`a1fa7368`](https://github.com/doctor-smith/solawi-bid/commit/a1fa7368b2940d207f182dfd27df20eb93852443) |
| [`infrastructure/ansible/deploy-application.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.yml#L138) | 138–139, 141–147, 149–153, 167–170, 216–217, 219–225, 227–231 | [`a1bcd46c`](https://github.com/doctor-smith/solawi-bid/commit/a1bcd46ccf9024ba2ef6431120529defe80f077e) |
| [`infrastructure/ansible/deploy-application.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/deploy-application.yml#L173) | 173 | [`85e6d25e`](https://github.com/doctor-smith/solawi-bid/commit/85e6d25e126ac8e55fff507f7fd6c872f0daec1a) |
| [`infrastructure/ansible/install-server.requirements.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/install-server.requirements.yml#L1) | 1–3, 5–6 | [`08e9672c`](https://github.com/doctor-smith/solawi-bid/commit/08e9672c1f18b45858963ba6f0a6c36c8e764f9b) |
| [`infrastructure/ansible/install-server.requirements.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/install-server.requirements.yml#L4) | 4 | [`888362f7`](https://github.com/doctor-smith/solawi-bid/commit/888362f73368c0da7c217ad91bde20ab5bb1b81a) |
| [`infrastructure/ansible/install-server.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/install-server.yml#L1) | 1–5, 7–10, 12–25, 28–34, 37–38, 40–45, 48–49, 56–60 | [`08e9672c`](https://github.com/doctor-smith/solawi-bid/commit/08e9672c1f18b45858963ba6f0a6c36c8e764f9b) |
| [`infrastructure/ansible/install-server.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/install-server.yml#L6) | 6, 11 | [`888362f7`](https://github.com/doctor-smith/solawi-bid/commit/888362f73368c0da7c217ad91bde20ab5bb1b81a) |
| [`infrastructure/ansible/install-server.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/ansible/install-server.yml#L36) | 36, 46–47, 50–55 | [`a1bcd46c`](https://github.com/doctor-smith/solawi-bid/commit/a1bcd46ccf9024ba2ef6431120529defe80f077e) |
| [`infrastructure/database/setup.sql`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/database/setup.sql#L1) | 1–6 | [`7684a633`](https://github.com/doctor-smith/solawi-bid/commit/7684a633a7fe569c4f824635c1ec0cb64b57fb96) |
| [`infrastructure/docker/Dockerfile-Backend`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/docker/Dockerfile-Backend#L3) | 3–6, 61, 64–65, 74–75, 79 | [`7684a633`](https://github.com/doctor-smith/solawi-bid/commit/7684a633a7fe569c4f824635c1ec0cb64b57fb96) |
| [`infrastructure/docker/Dockerfile-Frontend`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/docker/Dockerfile-Frontend#L4) | 4–6, 43, 52, 64 | [`7684a633`](https://github.com/doctor-smith/solawi-bid/commit/7684a633a7fe569c4f824635c1ec0cb64b57fb96) |
| [`infrastructure/docker/Dockerfile-Frontend`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/docker/Dockerfile-Frontend#L59) | 59–60, 62 | [`1d9c264d`](https://github.com/doctor-smith/solawi-bid/commit/1d9c264d02f636a051f31a8c5622994b6bb496ff) |
| [`infrastructure/docker/Dockerfile-Frontend`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/docker/Dockerfile-Frontend#L61) | 61, 63, 66 | [`f85ab354`](https://github.com/doctor-smith/solawi-bid/commit/f85ab354b117b43bbcb7845e0298f450914951b0) |
| [`infrastructure/docker/Dockerfile-Frontend`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/docker/Dockerfile-Frontend#L65) | 65 | [`85e6d25e`](https://github.com/doctor-smith/solawi-bid/commit/85e6d25e126ac8e55fff507f7fd6c872f0daec1a) |
| [`infrastructure/nginx/default.conf`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/nginx/default.conf#L1) | 1, 3–5, 8–9, 11–13, 22 | [`f85ab354`](https://github.com/doctor-smith/solawi-bid/commit/f85ab354b117b43bbcb7845e0298f450914951b0) |
| [`infrastructure/nginx/default.conf`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/nginx/default.conf#L2) | 2, 6–7, 10 | [`85e6d25e`](https://github.com/doctor-smith/solawi-bid/commit/85e6d25e126ac8e55fff507f7fd6c872f0daec1a) |
| [`solawi-bid-backend/src/main/resources/application.env.conf`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/solawi-bid-backend/src/main/resources/application.env.conf#L1) | 1–41 | [`7684a633`](https://github.com/doctor-smith/solawi-bid/commit/7684a633a7fe569c4f824635c1ec0cb64b57fb96) |
| [`solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/application/data/env/service.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/solawi-bid-frontend/src/jsMain/kotlin/org/solyton/solawi/bid/application/data/env/service.kt#L5) | 5–7, 10, 12–18, 33–36, 38–44, 46–56 | [`1d9c264d`](https://github.com/doctor-smith/solawi-bid/commit/1d9c264d02f636a051f31a8c5622994b6bb496ff) |
| [`solawi-bid-frontend/src/main/resources/config.json`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/solawi-bid-frontend/src/main/resources/config.json#L1) | 1–3, 5 | [`1d9c264d`](https://github.com/doctor-smith/solawi-bid/commit/1d9c264d02f636a051f31a8c5622994b6bb496ff) |
| [`solawi-bid-frontend/src/main/resources/config.json`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/solawi-bid-frontend/src/main/resources/config.json#L4) | 4 | [`48f1c01e`](https://github.com/doctor-smith/solawi-bid/commit/48f1c01e9dbcf68af92515215306a6873a1d5f75) |
| [`solawi-bid-frontend/src/main/resources/config.json.template`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/solawi-bid-frontend/src/main/resources/config.json.template#L1) | 1–5, 7 | [`1d9c264d`](https://github.com/doctor-smith/solawi-bid/commit/1d9c264d02f636a051f31a8c5622994b6bb496ff) |

### aiinhuu

| File at the reference revision | Lines | Source commit |
|---|---|---|
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L519) | 519 | [`0b1a7944`](https://github.com/doctor-smith/solawi-bid/commit/0b1a7944c9035eba12ba0258095105170ecbd842) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L521) | 521, 620 | [`1d589d17`](https://github.com/doctor-smith/solawi-bid/commit/1d589d1790605fb3c9b1f78a15d7f7f00cb36877) |
| [`.github/workflows/CI.yml`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/.github/workflows/CI.yml#L525) | 525, 581 | [`7d47afc0`](https://github.com/doctor-smith/solawi-bid/commit/7d47afc09d46ec870710fc42ced5a16f12680ffc) |
| [`e2e/README.md`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/README.md#L1) | 1–4, 29, 51, 110, 112 | [`1e3ca1ae`](https://github.com/doctor-smith/solawi-bid/commit/1e3ca1ae53b74c9a1d6b6a1cfedc2d5f22d0042c) |
| [`e2e/build.gradle.kts`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/build.gradle.kts#L5) | 5–6, 10–13, 16–18, 21, 35–36, 43, 45–50, 56 | [`72184907`](https://github.com/doctor-smith/solawi-bid/commit/72184907230ea87ce8052c9069c892747c2954b2) |
| [`e2e/build.gradle.kts`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/build.gradle.kts#L58) | 58–65 | [`7d47afc0`](https://github.com/doctor-smith/solawi-bid/commit/7d47afc09d46ec870710fc42ced5a16f12680ffc) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/TestUtils.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/TestUtils.kt#L3) | 3–4, 11–13, 34, 37, 40–41, 66–68, 70–73, 82 | [`72184907`](https://github.com/doctor-smith/solawi-bid/commit/72184907230ea87ce8052c9069c892747c2954b2) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/TestUtils.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/TestUtils.kt#L9) | 9, 76, 78–81 | [`005d54f6`](https://github.com/doctor-smith/solawi-bid/commit/005d54f652b3dfe7af240e06b848b9debbe55e77) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/TestUtils.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/TestUtils.kt#L10) | 10 | [`3dd1cd46`](https://github.com/doctor-smith/solawi-bid/commit/3dd1cd46648e7e715e7e26fe90382c0d558c6339) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt#L10) | 10, 15–17, 20, 23–30, 32, 34–40, 42–44, 49, 51–54, 56, 58–61, 63–68, 70–76, 80, 83–88 | [`72184907`](https://github.com/doctor-smith/solawi-bid/commit/72184907230ea87ce8052c9069c892747c2954b2) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt#L14) | 14 | [`005d54f6`](https://github.com/doctor-smith/solawi-bid/commit/005d54f652b3dfe7af240e06b848b9debbe55e77) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt#L31) | 31 | [`3dd1cd46`](https://github.com/doctor-smith/solawi-bid/commit/3dd1cd46648e7e715e7e26fe90382c0d558c6339) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt#L47) | 47 | [`a27d55d0`](https://github.com/doctor-smith/solawi-bid/commit/a27d55d04f30d18ddb3f07bc5055f92f72341540) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt#L50) | 50 | [`3b649859`](https://github.com/doctor-smith/solawi-bid/commit/3b64985927a2837b5c38fa3c9caf6e7759e647ed) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/application/NavigationTest.kt#L69) | 69, 82 | [`e571b0a9`](https://github.com/doctor-smith/solawi-bid/commit/e571b0a98deb1fbbfdca00a705a5d9f9e5bb092b) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/module/authentication/LoginTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/module/authentication/LoginTest.kt#L7) | 7, 9–10, 17–22, 25–29, 31, 35–42, 45, 52–55, 60–61, 64, 67, 71–73, 75–77 | [`72184907`](https://github.com/doctor-smith/solawi-bid/commit/72184907230ea87ce8052c9069c892747c2954b2) |
| [`e2e/src/test/kotlin/org/solyton/solawi/bid/test/module/authentication/LoginTest.kt`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/e2e/src/test/kotlin/org/solyton/solawi/bid/test/module/authentication/LoginTest.kt#L30) | 30 | [`6a75ff87`](https://github.com/doctor-smith/solawi-bid/commit/6a75ff87dde2350cc2792a59c6f9cf0a5a574091) |
| [`infrastructure/apache/httpd.conf`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/infrastructure/apache/httpd.conf#L1) | 1–31 | [`005d54f6`](https://github.com/doctor-smith/solawi-bid/commit/005d54f652b3dfe7af240e06b848b9debbe55e77) |
| [`settings.gradle.kts`](https://github.com/doctor-smith/solawi-bid/blob/0204c4740f302a79a3c8ac4f22f76178bea6fdf4/settings.gradle.kts#L34) | 34, 36 | [`72184907`](https://github.com/doctor-smith/solawi-bid/commit/72184907230ea87ce8052c9069c892747c2954b2) |
