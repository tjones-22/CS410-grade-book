#!/bin/sh
# Delete this Compose project's database records and initialize the current resources/schema.sql afresh.
set -eu

project_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$project_dir"

# Check credentials/configuration before removing the existing database volume.
docker compose config --quiet
echo "Deleting this project's Docker database volume and all its records."
docker compose down --volumes
docker compose up -d --wait --wait-timeout 180 mysql
echo 'Database recreated from resources/schema.sql; previous records have been deleted.'
