# Component licences

Copyright 2024 Dr. Florian Schmidt. Retain all other authors' notices.

## Separate Apache-2.0 material

Project-owned standalone E2E tests, documentation and tooling in `e2e/`,
deployment actions in `.github/actions/`, workflows install-server.yml and
deploy_d_temp_test.yml in `.github/workflows/`,
deployment files in `infrastructure/`, root `docker-compose*.yml` and
`.dockerignore` remain under [Apache License 2.0](LICENSES/Apache-2.0.txt).
This also covers the standalone setup and operations guide in README.md
from “Running the project” onwards. Separately licensed dependencies,
assets and embedded third-party material retain their own terms.

## Apache contributions in the combined program

The following earlier contributions retain Apache-2.0 terms wherever
they survive, including moved portions. Paths identify areas, not ownership
of whole files. The combined program is governed by LICENSE.

The current .github/workflows/CI.yml as a whole is offered under GNU AGPL
version 3 only. This independent workflow has its own notice in the file.
Prior Apache-2.0 contributions by Kai and aiinhuu remain available under
Apache-2.0. Their inclusion does not extend the additional attribution term
to their work. Earlier grants for previous revisions remain effective.

- Kai Knöpfle (Joystick01 / kknoepfle-exxeta) — frontend application/data/env/service.kt,
  config.json and config.json.template, backend application.env.conf,
  CI, deployment and operational documentation.
- aiinhuu (ainhu) — E2E documentation, build and tests, settings.gradle.kts,
  shared CI, Docker, server and frontend configuration including config.json
  and config.json.template.

Keep earlier Apache grants and applicable copyright, patent, trademark,
attribution and NOTICE information. Supply the Apache licence and prominently
mark changed files. No section 7(b) term is imposed on these portions.
Include scripts required as Corresponding Source even if licensed separately.

See [third-party notices](THIRD_PARTY_NOTICES.md) and bundled licence files.
