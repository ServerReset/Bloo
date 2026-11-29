#!/usr/bin/env bash
# Upload the phone bundle and the watch bundle to Google Play, as SEPARATE RELEASES.
#
# Why this exists rather than the upload-google-play action, which is otherwise perfectly good: it
# builds ONE release holding every version code it uploaded, and Play answers a release holding two
# bundles of the same applicationId with a bare 500 -- "Internal error encountered." -- with no
# validation message. Every attempt that carried one bundle committed; every attempt that carried two
# failed that way.
#
# Play's own packaging docs explain the shape: a watch build's version code "must be unique across all
# form factors", which is only meaningful if each form factor is its own release on the track. So the
# track update below carries two release objects, one per bundle, rather than one holding both.
#
# Env:
#   PLAY_SERVICE_ACCOUNT_JSON_FILE  path to the service-account json          (required)
#   PLAY_PACKAGE                    defaults to com.bloo.bluelink
#   PLAY_TRACKS                     comma-separated, defaults to internal,alpha
#   PLAY_STATUS                     draft | completed, defaults to completed
#   PLAY_BUNDLES                    comma-separated .aab paths                (required)
set -euo pipefail

SA="${PLAY_SERVICE_ACCOUNT_JSON_FILE:?path to the service-account json}"
PKG="${PLAY_PACKAGE:-com.bloo.bluelink}"
TRACKS="${PLAY_TRACKS:-internal,alpha}"
STATUS="${PLAY_STATUS:-completed}"
BUNDLES="${PLAY_BUNDLES:?comma-separated .aab paths}"

[ -f "$SA" ] || { echo "::error::service account json not found at $SA"; exit 1; }
IFS=',' read -ra FILES <<< "$BUNDLES"
for f in "${FILES[@]}"; do
  [ -f "$f" ] || { echo "::error::no bundle at $f"; exit 1; }
  echo "bundle: $f ($(stat -c%s "$f") bytes)"
done
echo "tracks: $TRACKS   status: $STATUS"

work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT
client_email="$(jq -r .client_email "$SA")"
jq -r .private_key "$SA" > "$work/key.pem"

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
header="$(printf '{"alg":"RS256","typ":"JWT"}' | b64url)"
now="$(date +%s)"
claims="$(printf '{"iss":"%s","scope":"https://www.googleapis.com/auth/androidpublisher","aud":"https://oauth2.googleapis.com/token","iat":%s,"exp":%s}' \
  "$client_email" "$now" "$((now + 3600))" | b64url)"
sig="$(printf '%s.%s' "$header" "$claims" | openssl dgst -sha256 -sign "$work/key.pem" -binary | b64url)"
token="$(curl -fsS -X POST https://oauth2.googleapis.com/token \
  -d grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer \
  -d assertion="$header.$claims.$sig" | jq -r .access_token)"
[ -n "$token" ] && [ "$token" != "null" ] || { echo "::error::could not get an access token"; exit 1; }

api="https://androidpublisher.googleapis.com/androidpublisher/v3/applications/$PKG"
upload="https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/$PKG"
auth=(-H "Authorization: Bearer $token")

# prints the body, fails loudly on a non-2xx, and never swallows either
call() {
  local method="$1" url="$2"; shift 2
  local body status
  body="$(curl -sS -X "$method" "${auth[@]}" -H "Content-Type: application/json" -w $'\n%{http_code}' "$@" "$url")"
  status="${body##*$'\n'}"; body="${body%$'\n'*}"
  if [ "${status:0:1}" != "2" ]; then
    # STDERR, deliberately. On stdout this text gets captured by any `$(call ...)` and then silently
    # dropped, which has now happened twice: once eaten by jq as input, once held in a variable and
    # never printed. stderr cannot be swallowed by a command substitution.
    echo "::warning::HTTP $status from $method $url" >&2
    echo "$body" >&2
    # RETURN, not exit. `call` is used as `call ... || handler` for the steps that are allowed to fail,
    # and `exit` inside a function tears the whole script down before that handler can run. That is why
    # a best-effort cleanup reported itself as a fatal error: the `|| true` never got control.
    return 1
  fi
  printf '%s' "$body"
}

echo; echo "--- opening an edit"
edit_out="$(call POST "$api/edits")" || { echo "::error::could not open an edit"; echo "$edit_out"; exit 1; }
edit="$(printf '%s' "$edit_out" | jq -r .id)"
[ -n "$edit" ] && [ "$edit" != "null" ] || { echo "::error::no edit id in: $edit_out"; exit 1; }
echo "edit $edit"

# What Play already has, before anything is written. A form-factor track -- wear:internal, and so on --
# is NOT created by uploading a bundle. It appears only once something is written to it, and a PUT to
# one Play has never seen is a flat "Track not found: wear:internal". That is the 404 the watch kept
# hitting, and it is why nothing has ever reached a watch track.
echo "tracks Play already has:"
call GET "$api/edits/$edit/tracks" | jq -r '.tracks[]? | "  \(.track)"' || true

# One bundle upload per file, collecting the version code Play assigns to each.
# Per FORM FACTOR, because those are separate tracks: Play prefixes form-factor track ids, e.g.
# "wear:production". That prefix is the whole answer -- one release per track, one track per form
# factor. The phone bundle is "app-play-release.aab", the watch one "wear-play-release.aab", and the
# filenames are what say which is which.
phone_codes=(); wear_codes=()
# Watch only: publish a watch bundle Play already holds (by version code) without uploading anything or touching the phone. For a
# run whose phone release committed but whose watch did not: a full re-run would re-upload a used version code.
WEAR_ONLY="${PLAY_WEAR_ONLY_CODE:-}"
if [ -n "$WEAR_ONLY" ]; then
  echo "watch only: publishing the uploaded watch bundle $WEAR_ONLY; no upload, the phone is left as it is"
  wear_codes=("$WEAR_ONLY"); FILES=()
fi
for f in "${FILES[@]}"; do
  echo "uploading $(basename "$f")"
  resp="$(curl -sS -X POST "${auth[@]}" -H "Content-Type: application/octet-stream" \
    --data-binary "@$f" -w $'\n%{http_code}' \
    "$upload/edits/$edit/bundles?uploadType=media")"
  status="${resp##*$'\n'}"; body="${resp%$'\n'*}"
  if [ "${status:0:1}" != "2" ]; then
    echo "::error::HTTP $status uploading $(basename "$f")"; echo "$body" | head -20; exit 1
  fi
  code="$(printf '%s' "$body" | jq -r .versionCode)"
  echo "  -> versionCode $code"
  case "$(basename "$f")" in
    wear-*) wear_codes+=("$code") ;;
    *)      phone_codes+=("$code") ;;
  esac
done
# One release, one version code. That is the only shape the API accepts: a release holding two form
# factors 500s with "Internal error encountered", and two releases on one track 400s with "Only one
# completed release is allowed". So the phone is released on <track> below, and the watch gets its own
# edit and its own form-factor track, where a refusal cannot touch the phone.

IFS=',' read -ra LIST <<< "$TRACKS"

# The phone goes first, in its own edit, and its commit is the one that must succeed. Everything the
# user has asked for on Play is the phone, so a watch problem must not be able to take it down -- which
# is exactly what happened for the last six runs.
phone_tracks=()
for t in "${LIST[@]}"; do phone_tracks+=("$(echo "$t" | xargs)"); done

# Create a form-factor track that does not exist yet. Play does not make one just because a bundle of
# that form factor was uploaded: a write is what brings it into being, and the first write is refused
# with "Track not found: wear:alpha". So the order has to be create, then write.
#
# Creating takes a TrackConfig, NOT a Track, per Play's own discovery document:
#
#   track       Required. Identifier of the new track.
#   type        Required. TRACK_TYPE_UNSPECIFIED | CLOSED_TESTING
#   formFactor  Required. FORM_FACTOR_UNSPECIFIED | DEFAULT | WEAR | AUTOMOTIVE
#
# `type` documents "the only supported value is closedTesting". And when the form factor is not set up,
# Play answers with the exact remedy rather than a code:
#
#   400 FAILED_PRECONDITION
#   "Form factor 'wear' is not configured. Configure this form factor in 'Advanced settings' page on
#    Play Console."
#
# That is a one-time console setting and there is no API for it, so it is left to Play to say. Once the
# form factor is configured, this call is what creates the track and the watch publishes with nothing
# further.
ensure_track() {
  local track="$1" form_factor body e out
  case "$track" in
    wear:*)       form_factor="WEAR" ;;
    automotive:*) form_factor="AUTOMOTIVE" ;;
    *)            form_factor="DEFAULT" ;;
  esac
  body="$(jq -c -n --arg t "$track" --arg ff "$form_factor" \
    '{track: $t, type: "CLOSED_TESTING", formFactor: $ff}')"
  # ITS OWN EDIT, COMMITTED, before the release is written anywhere. That is the whole point: creating
  # a track and committing a release onto it in the SAME edit is a 500 from Play -- "Internal error
  # encountered.", no validation message -- which is what wear:alpha hit while wear:internal (made by
  # Play when the form factor was configured) committed fine. A custom closed-testing track has no
  # wear counterpart until something asks for one, and this is that ask.
  e="$(call POST "$api/edits" | jq -r .id)"
  if out="$(call POST "$api/edits/$e/tracks" -d "$body" 2>&1)"; then
    echo "  '$track' did not exist: created it (formFactor=$form_factor) and committed that first" >&2
    call POST "$api/edits/$e:commit" >/dev/null 2>&1 || true
  else
    # The expected case on every run after the first, so it is a note rather than an error -- but it
    # still says what Play said, because "already exists" and "refused" are different things.
    echo "  '$track' was not created; Play said: $(printf '%s' "$out" | grep -o '"message":[^,]*' | head -1)" >&2
  fi
  call DELETE "$api/edits/$e" >/dev/null 2>&1 || true
}

# assign one release, with its own version codes, to one track
assign_to_edit() {
  local edit_id="$1" track="$2"; shift 2
  local codes_json rel payload out
  codes_json="$(printf '%s\n' "$@" | jq -R . | jq -s .)"
  # Patch notes, when the workflow has generated them. Play takes them PER LANGUAGE on the release, and
  # they are the one thing GitHub gets and Play never did: the release object here carried only a status
  # and version codes, so every Play revision shipped with an empty "What's new" while the GitHub release
  # for the same build carried the changelog. Same text, same build number, both stores.
  local notes_json="[]"
  if [ -n "${PLAY_NOTES_FILE:-}" ] && [ -f "$PLAY_NOTES_FILE" ]; then
    # Play caps this at 500 characters; trimmed here rather than refused by the API.
    notes_json="$(jq -c -n --rawfile t "$PLAY_NOTES_FILE" '[{language: "en-US", text: ($t | .[0:480])}]')"
  fi
  rel="$(jq -c -n --arg status "${ASSIGN_STATUS:-$STATUS}" --argjson codes "$codes_json" --argjson notes "$notes_json" \
    '{status: $status, versionCodes: $codes, releaseNotes: $notes}')"
  payload="$(jq -c -n --arg track "$track" --argjson rel "$rel" '{track: $track, releases: [$rel]}')"
  echo; echo "--- $track <- $(printf '%s,' "$@" | sed 's/,$//')"

  if ! out="$(call PUT "$api/edits/$edit_id/tracks/$track" -d "$payload")"; then
    # No attempt to CREATE the track here, deliberately: creating one means committing another edit,
    # and committing any edit invalidates this one -- so the retry would answer "This Edit has been
    # deleted." The caller ensures its form-factor tracks exist BEFORE opening the edit it writes
    # releases into (see the watch section).
    echo "::error::could not assign to '$track'"
    return 1
  fi

  printf '%s' "$out" | jq -r '.releases[]? | "  release: status=\(.status) versionCodes=\((.versionCodes // [])|join(","))"' >&2 || true
}

# (Defined here, ahead of the phone section, because the watch-only path skips that section but reads back with it too.)
read_track_in() {
  local e="$1" t="$2" out i
  for i in 1 2 3; do
    if out="$(call GET "$api/edits/$e/tracks/$t" 2>/dev/null)"; then
      printf '%s' "$out" | jq -r '[(.releases // [])[] | (.versionCodes // [])[]] | join(",")'
      return 0
    fi
    [ "$i" -lt 3 ] && sleep 2
  done
  echo "::warning::could not read back '$t' -- Play returned an error three times" >&2
  return 1
}
if [ -n "$WEAR_ONLY" ]; then
  call DELETE "$api/edits/$edit" >/dev/null 2>&1 || true
  verify_edit="$(call POST "$api/edits" | jq -r .id)"
else
for track in "${phone_tracks[@]}"; do
  assign_to_edit "$edit" "$track" "${phone_codes[@]}"
done

echo; echo "--- committing the phone release"
commit_out="$(call POST "$api/edits/$edit:commit")" || {
  echo "::error::the phone commit failed, so NOTHING was published"
  [ -n "${commit_out:-}" ] && echo "$commit_out" >&2
  exit 1
}
echo "  commit response: ${commit_out:-<empty>}"
# Said the moment the commit lands, before the read-back below can fail: the workflow's retry looks for this
# line, and a 503 in the read-back must not read as "nothing committed" (a re-run re-uploads a used version code).
echo "PHONE COMMITTED: $PKG"

# Read it back. "Committed" is a claim; this is the check. A fresh edit only ever sees the last
# committed state.
echo; echo "--- verifying the phone against a fresh edit"
verify_edit="$(call POST "$api/edits" | jq -r .id)"
# The read-back, with a few tries. A transient 503 HERE used to fail the whole run AFTER the release
# had committed -- so the watch step, which runs next, never ran at all. That is why wear:alpha sat at
# 10003052 for several builds while the phone on the same track was current: the phone kept committing,
# the read-back kept hitting a 503, and the run kept dying before the watch.
read_track() { read_track_in "$verify_edit" "$1"; }
ok=1
for track in "${phone_tracks[@]}"; do
  seen="$(read_track "$track")"
  echo "  $track now holds: ${seen:-<nothing>}"
  for c in "${phone_codes[@]}"; do
    case ",$seen," in *",$c,"*) ;; *) echo "::error::$track does NOT hold $c -- the commit did not take"; ok=0 ;; esac
  done
done
[ "$ok" = "1" ] || exit 1
echo "PHONE PUBLISHED: $PKG -> $(printf '%s,' "${phone_tracks[@]}" | sed 's/,$//') holds $(printf '%s,' "${phone_codes[@]}" | sed 's/,$//')"
fi

# ---------------------------------------------------------------------------------------------------
# The watch, in a SECOND edit, deliberately: its own commit, so a refused form-factor track cannot
# undo the phone's. Play would roll the whole thing back if this shared an edit, and the phone is what
# everyone actually asked for.
if [ "${#wear_codes[@]}" -eq 0 ]; then
  echo; echo "no watch bundle in this run"
  call DELETE "$api/edits/$verify_edit" >/dev/null || true
  exit 0
fi

echo; echo "=== the watch, in its own edit ==="
# The form-factor tracks FIRST, each in its own committed edit -- and only then the edit that holds the
# releases. Order matters: committing an edit invalidates every other open one, so an edit opened
# before this would be dead by the time a release was written to it. (That is exactly what happened:
# the create succeeded, and the assignment answered "This Edit has been deleted.")
for track in "${phone_tracks[@]}"; do
  ensure_track "wear:$track" || true
done
watch_edit="$(call POST "$api/edits" | jq -r .id)"
watch_ok=1
for track in "${phone_tracks[@]}"; do
  assign_to_edit "$watch_edit" "wear:$track" "${wear_codes[@]}" || { watch_ok=0; continue; }
done
if [ "$watch_ok" = "1" ]; then
  echo; echo "--- committing the watch release"
  if wout="$(call POST "$api/edits/$watch_edit:commit" 2>&1)"; then
    echo "  commit response: ${wout:-<empty>}"
    # A FRESH edit for THIS read-back. The commit above invalidated the edit the phone verification
    # used -- Play is single-writer per app -- so reading through that one answered "This Edit has
    # been deleted.", which made a completely good watch publish report itself as a failure. (And the
    # retry that followed then re-uploaded an already-committed version code.)
    watch_verify_edit="$(call POST "$api/edits" | jq -r .id)"
    for track in "${phone_tracks[@]}"; do
      seen="$(read_track_in "$watch_verify_edit" "wear:$track")"
      echo "  wear:$track now holds: ${seen:-<nothing>}"
      for c in "${wear_codes[@]}"; do
        case ",$seen," in *",$c,"*) ;; *) echo "::warning::wear:$track does not hold $c"; watch_ok=0 ;; esac
      done
    done
    call DELETE "$api/edits/$watch_verify_edit" >/dev/null || true
  else
    # A form-factor track CREATED through the API has no country availability, and
    # edits.countryAvailability is read-only -- there is no API to set it. Play refuses a COMPLETED
    # release on such a track ("Release in track targeting no countries"), but a DRAFT release is not
    # served, so it is accepted. That puts the watch ON the track, one "roll out" from the console,
    # rather than not there at all.
    if printf '%s' "${wout:-}" | grep -qi "targeting no countries"; then
      echo "::warning::a track with no country availability cannot take a completed release. Publishing the watch as a DRAFT instead: roll it out from the console, or set that track's countries once (Test and release -> the track -> the Wear OS form factor -> Countries/regions) and it completes itself from then on."
      ASSIGN_STATUS=draft
      draft_ok=1
      for track in "${phone_tracks[@]}"; do
        # Commit each wear:$track in its own edit so a track with countries (e.g. wear:internal)
        # still publishes as completed even when another (e.g. wear:alpha) must fall back to draft.
        # (Testers are copied after the release commits, in their own edit: see "watch testers" below.)
        t_edit="$(call POST "$api/edits" | jq -r .id)"
        ASSIGN_STATUS="$STATUS"
        if assign_to_edit "$t_edit" "wear:$track" "${wear_codes[@]}" && call POST "$api/edits/$t_edit:commit" >/dev/null 2>&1; then
          echo "  wear:$track committed as $STATUS"
        else
          call DELETE "$api/edits/$t_edit" >/dev/null 2>&1 || true
          t_edit="$(call POST "$api/edits" | jq -r .id)"
          ASSIGN_STATUS=draft
          assign_to_edit "$t_edit" "wear:$track" "${wear_codes[@]}" && call POST "$api/edits/$t_edit:commit" >/dev/null 2>&1 || draft_ok=0
          call DELETE "$api/edits/$t_edit" >/dev/null 2>&1 || true
        fi
      done
      ASSIGN_STATUS=
      if [ "$draft_ok" = "1" ]; then
        echo "WATCH PUBLISHED AS A DRAFT: $PKG -> $(printf 'wear:%s,' "${phone_tracks[@]}" | sed 's/,$//') holds $(printf '%s,' "${wear_codes[@]}" | sed 's/,$//')"
        watch_ok=1
      else
        echo "::warning::the draft was refused too -- the phone is published, the watch is not"
        watch_ok=0
      fi
      true
    else
      echo "::warning::the watch commit was refused -- the phone is published, the watch is not"
      echo "  Play said: ${wout:-<nothing>}"
      watch_ok=0
    fi
  fi
else
  call DELETE "$api/edits/$watch_edit" >/dev/null || true
fi
call DELETE "$api/edits/$verify_edit" >/dev/null || true

if [ "$watch_ok" = "1" ]; then
  echo "WATCH PUBLISHED: $PKG -> wear:<track> holds $(printf '%s,' "${wear_codes[@]}" | sed 's/,$//')"
  # Each form-factor track keeps its own testers. A wear: track with none shows the watch app as "not compatible" to a tester on
  # the phone's alpha (GitHub issue #14), so copy the phone track's Google Groups across. In its OWN edit, after the release has
  # committed: written into the release's edit it got that commit refused. Best effort; the API sees Google Groups only, so an
  # email list has to be added to the Wear OS track in the console by hand.
  echo; echo "--- watch testers"
  t_edit="$(call POST "$api/edits" | jq -r .id)"
  t_changed=0
  for track in "${phone_tracks[@]}"; do
    if t_groups="$(call GET "$api/edits/$t_edit/testers/$track" 2>/dev/null)" && \
       echo "$t_groups" | jq -e '(.googleGroups // []) | length > 0' >/dev/null 2>&1; then
      t_payload="$(echo "$t_groups" | jq -c '{googleGroups: .googleGroups}')"
      if call PUT "$api/edits/$t_edit/testers/wear:$track" -d "$t_payload" >/dev/null 2>&1; then
        echo "  wear:$track: $(echo "$t_groups" | jq '.googleGroups | length') Google Group(s) from $track"; t_changed=1
      else
        echo "::warning::could not copy $track's testers to wear:$track"
      fi
    else
      echo "  $track has no Google Group testers the API can see; add its testers to wear:$track in the console"
    fi
  done
  if [ "$t_changed" = "1" ]; then
    if t_out="$(call POST "$api/edits/$t_edit:commit" 2>&1)"; then echo "  watch testers saved"
    else echo "::warning::the watch testers were not saved: ${t_out:-no answer}"; fi
  else
    call DELETE "$api/edits/$t_edit" >/dev/null 2>&1 || true
  fi
else
  echo "::warning::the watch did not publish. The phone release is unaffected."
  echo "  Its bundle is uploaded and sits in the store's bundle library, so nothing is lost."
  echo "  If Play's reason above is 'Form factor is not configured': set it once at Play Console ->"
  echo "  Advanced settings -> form factors. There is no API for that setting, which is the only reason"
  echo "  this step cannot do it. After it is set, this step publishes the watch on every run with"
  echo "  nothing further to do."
fi

# What the tracks look like at the end. If a wear: track shows up here that was not there at the start,
# the form factor has been enabled, and the next run publishes the watch with no further involvement.
echo; echo "--- tracks now"
final_edit="$(call POST "$api/edits" | jq -r .id)"
call GET "$api/edits/$final_edit/tracks" | jq -r '.tracks[]? | "  \(.track)"' || true
call DELETE "$api/edits/$final_edit" >/dev/null || true
