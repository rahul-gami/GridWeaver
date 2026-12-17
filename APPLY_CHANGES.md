# Applying the Day 5–6 update

This ZIP is a source update for the existing GridWeaver repository. It intentionally excludes `.git`, `node_modules`, Maven `target`, and frontend build output so your local Git history and installed dependencies are not replaced.

1. Stop the currently running GridWeaver backend.
2. Make a backup of your existing `GridWeaver` folder.
3. Extract this ZIP. It contains a `GridWeaver/` folder.
4. Copy the extracted folder's contents over your existing `~/Documents/Project/GridWeaver/` folder, allowing the updated files to replace their old versions. Keep the existing `.git` folder untouched.
5. In Terminal:

```bash
cd ~/Documents/Project/GridWeaver/backend
./mvnw test
./mvnw package
```

6. If backend tests pass, start the local backend:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

7. In another Terminal window, from the project root, run the Day 6 measurement:

```bash
cd ~/Documents/Project/GridWeaver
python3 scripts/run-10k-load.py
```

8. Confirm `docs/results/simulator-10000-tasks.json` exists and reports `COMPLETED` with `failedTasks: 0` before treating the 10,000-task workload as verified.
9. Review the changes, then commit only after local verification.

```bash
cd ~/Documents/Project/GridWeaver
git status
git add README.md DAILY_PROGRESS.md APPLY_CHANGES.md backend docs/API.md docs/PERFORMANCE.md scripts
# Inspect the staged diff before committing:
git diff --cached --stat
git diff --cached
```

Do not commit a performance claim until the generated measurement JSON has been reviewed.
