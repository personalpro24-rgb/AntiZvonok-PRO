# Public organization phone directory
The data from OpenStreetMap in this repository is © OpenStreetMap contributors, made available under the Open Data Commons Open Database License (ODbL) v1.0.
- Attribution and source information: https://www.openstreetmap.org/copyright
- License: https://opendatacommons.org/licenses/odbl/1-0/
- The derived directory database (including snapshots and merged organizations.tsv) is available under ODbL 1.0. Software source code is separate from the database.
- Each imported entry includes the original OSM object URL and attribution. Official numbers have their own official website source. OSM matches are community-contributed public contact information, **not independently verified official caller identification or proof of the caller's identity**. They never imply a spam classification or modify blocking.
- Only a restricted set of institutional and commercial categories and fully specified Russian fixed-line/toll-free phones are imported. No mobile numbers or contributor metadata; no user call history. Conflicting organization labels for the same number are excluded; individually verified official entries take precedence.

## Update without an APK
The Android 3.3 app downloads the file app/src/main/assets/organizations.tsv from branch directory-v1 and checks revision, format and limits (2 MiB / 20,000 entries). New revisions are atomic and are independent of release branches. The OTA file stays within Android 3.3's existing limits. The size cap, not a goal of unlimited coverage, is the current constraint.

## Development workflow
1. Download a regional public PBF (with contributor metadata removed) from https://download.geofabrik.de/russia.html. Do not query OSM for each Android call. Use compressed city snapshots for the initial directory from limited, named POIs via the Overpass API; prefer regional public extracts for regular expansion, and honor each source's usage conditions.
2. Install pyosmium in a developer environment: python -m pip install osmium. Run:
   python directory-data/import_directory.py import REGION path/to/extract.osm.pbf
   JSON from a bounded Overpass query is also supported for one-time city snapshots.
3. Build from the latest existing branch copy, including all compressed snapshots:
   python directory-data/import_directory.py build app/src/main/assets/organizations.tsv
4. Validate and publish only if a real, non-empty snapshot passes checks; preserve prior data on errors, reject unexpectedly shrinking snapshots, increment revision only when actual directory contents change. Commit only to directory-v1, with latest branch head as parent and a non-force ref update with expected head. No APK, no GitHub Actions. If a data set update exceeds the app limit, preserve official entries and prioritize banks, insurance, telecom, public services and healthcare; extend the app's capacity separately before growing further.

Initial revision 2: Moscow, St Petersburg, Kirov, Yekaterinburg, Kazan, Novosibirsk, plus 17 individually sourced official contacts. Initial OSM snapshots were obtained on 2026-12-29. They are approximate public map data, not a verified list of outbound calling numbers.
