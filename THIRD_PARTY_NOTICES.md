# Third-party notices

## MariaDB Connector/J

The backend distribution uses MariaDB Connector/J 3.5.11, copyright
MariaDB Corporation Ab and contributors, under the GNU Lesser General Public
License, version 2.1 or (at your option) any later version (LGPL-2.1-or-later).

Project: https://github.com/mariadb-corporation/mariadb-connector-j

Corresponding source for the distributed version:
https://github.com/mariadb-corporation/mariadb-connector-j/tree/3.5.11

The unmodified driver is distributed as a separate file under `/app/lib` in
the backend container. It can be replaced with an interface-compatible version
without rebuilding `server.jar`. The complete license text is included at
`third-party/licenses/MariaDB-Connector-J-LGPL-2.1.txt` and in the container at
`/app/licenses/MariaDB-Connector-J-LGPL-2.1.txt`.

This notice does not change the license of the Solawi Bid application itself.

## Frontend and database components

Font Awesome Free retains CC BY 4.0 for icons, SIL OFL 1.1 for fonts and
MIT for code. Preserve credits and distribute the applicable texts in
the bundled licence at `solawi-bid-frontend/src/main/resources/assets/fontawesome/LICENSE.txt`
(web path `/assets/fontawesome/LICENSE.txt`).

H2 2.2.220 ([source](https://github.com/h2database/h2database/tree/version-2.2.220),
[licence texts](LICENSES/H2-2.2.220.txt)) is available under [MPL 2.0 or EPL 1.0](https://www.h2database.com/html/license.html).
These components retain their own licences. This list is not a full inventory.

## wait-for-it

The backend resource `solawi-bid-backend/src/main/resources/wait-for-it.sh`
matches [upstream](https://github.com/vishnubob/wait-for-it/tree/81b1373f17855a4dc21156cfe1694c31d7d1792e).
Copyright (c) 2016 Giles Hall. Include the [MIT notice](LICENSES/wait-for-it-MIT.txt)
with copies or substantial portions, including in packaged resources.

## Browser JavaScript

The browser distribution includes @js-joda/core (BSD-3-Clause), qrcode,
dijkstrajs and encode-utf8 (MIT). Preserve the
[browser component notices](LICENSES/Browser-dependencies.txt) as well as
the generated Webpack licence files alongside their corresponding bundles.
