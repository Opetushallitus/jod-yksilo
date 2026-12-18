# JOD Yksilö Backend

Part of
the [Digital Service Ecosystem for Continuous Learning (JOD) project](https://wiki.eduuni.fi/pages/viewpage.action?pageId=404882394).

---

Copyright (c) 2024 The Finnish Ministry of Education and Culture, The Finnish
The Ministry of Economic Affairs and Employment, The Finnish National Agency of
Education (Opetushallitus) and The Finnish Development and Administration centre
for ELY Centres and TE Offices (KEHA).

Licensed under the European Union Public Licence EUPL-1.2 or later.

---

## Overview

Osaamispolku is a digital service that supports education and career planning, skills development
and employment. It is aimed at people making career and education choices, guidance counsellors,
education providers, employers and experts in public administration.

With Oma Osaamispolku (JOD Yksilö), anyone can map their own skills (osaaminen), find education to
develop them, explore career opportunities that fit their skills, and look into changing careers.

This repository is the backend of Oma Osaamispolku. It provides:

* The REST API for the JOD Yksilö UI: user profiles with their skills, experience, goals and plans,
  and search and suggestions for job (työmahdollisuus) and education (koulutusmahdollisuus)
  opportunities.
* Login with Suomi.fi and MPASSid, and integrations to Koski (study records), Työmarkkinatori
  (profile transfer) and Oppijanumerorekisteri (learner numbers).
* An external API for sharing opportunity and pseudonymised profile data with Tietoalusta.

Opportunities, skill extraction and recommendations are produced by the JOD Yksilö Kohtaanto
AI/ML services; this backend stores their data and calls their inference endpoints.

Other modules in this repository:

* `tmt-profiili-api`: generated client for the Työmarkkinatori profile API.
* `tmt-mock`, `mpassid-mock`: mock services for local development.

## Getting Started

The backend application is a Spring Boot 4 application that requires Java 25 and Docker, and uses
Gradle as a build tool.

* Install an OpenJDK 25 distribution (
  e.g. [Eclipse Temurin™](https://adoptium.net/temurin/releases/)).
* Install Docker with Docker Compose. It is used for the local services and for running the tests.
* Clone the repository.
* Run the application with `./gradlew bootRun`. It starts the local services with Docker Compose,
  and the database is initially empty. Log in at http://localhost:8080/yksilo/login with any
  username and the password `password`.

### Full local environment

The `local` profile needs configuration and data that are not in the repository. With access to the
development AWS account:

* Install the AWS CLI and `jq`.
* Set the AWS credentials and `DEV_BUCKET` environment variables, and run
  `./scripts/init-local-env.sh` to download the local configuration and import the data.
* Run the application with `./gradlew bootRun --args='--spring.profiles.active=local'`.

## Development

Build and test the application with `./gradlew build`.

To use the inference endpoints locally, some additional configuration is required. Please see the
(currently internal) documentation at https://wiki.eduuni.fi/pages/viewpage.action?pageId=488735698

### Code Style

Code style is enforced using Spotless and Checkstyle (based on Google Java Style).

* You can format the code with `./gradlew spotlessApply`.
* If using IntelliJ IDEA, the Checkstyle-IDEA and google-java-format plugins are recommended.

See [AGENTS.md](AGENTS.md) for the code, test and commit conventions. They apply to humans too.

### Database migrations

The database migrations are managed with Flyway, located in the
`src/main/resources/db/migration` directory.

The migrations should be named in the format `V<yyyymmdd>.<id>__<description>.sql`, where `<id>` is
the Jira issue number of the migration, and `<description>` is a short description of the migration.
For example, `V20250708.1234__add_new_table.sql`.
