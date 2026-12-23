# Postman Collection — Film Festival Submission Portal

## Import Steps
1. Open Postman and import:
   - `FilmFestivalSubmissionPortal.postman_collection.json`
   - `FilmFestivalSubmissionPortal.postman_environment.json`
2. Select the **Film Festival Submission Portal — Local** environment.
3. Replace `demoPassword` with your local `SEED_DEFAULT_PASSWORD` (if using dev seed data) or update the email variables to match your local accounts. Never commit real passwords or tokens.

## Recommended Request Order
1. **Authentication:** Run `Login (Organizer)`, `Login (Reviewer)`, and either `Register Filmmaker` or `Login (Filmmaker)`. Tokens and IDs are automatically saved to environment variables.
2. **Festivals:** Run `Create Festival (Organizer)` to populate `festivalId`.
3. **Film Entries & Submissions:** Run `Create Draft Film Entry (Filmmaker)` → optional `Upload Poster` (pick a local `.png`/`.jpg`/`.webp` file) → `Submit Film Entry` → optional `Shortlist Submitted Entry (Organizer)`.
4. **Assignments & Jury Reviews:** Run `Assign Reviewer (Organizer)` → `My Assignments (Reviewer)` → `Submit Jury Review (Reviewer)` → `Update Jury Review (Before Publish)` → `List Reviews For Entry (Organizer)`.
5. **Decisions & Notifications:** Run `Create Draft Decision (Organizer)` → `Publish Decision (Organizer)` → `Get Published Decision (Filmmaker)` → `My Notifications (Filmmaker)` → `Mark Notification Read (Filmmaker)`.
6. **Negative checks to verify manually:**
   - Re-run `Publish Decision` → expect `409 Conflict` (no duplicate notification).
   - Re-run `Update Jury Review` after publish → expect `409 Conflict`.
   - Call `List Reviews For Entry` using `{{filmmakerToken}}` → expect `403 Forbidden`.
   - Call `My Notifications` using `{{organizerToken}}` or `{{reviewerToken}}` → expect `403 Forbidden`.
