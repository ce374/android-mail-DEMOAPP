# Display Mailbox Package Format v1

A `mailbox.zip` authored by hand or exported by the app's **Settings → Display → Export ZIP**.
Import via **Settings → Display → Import ZIP**.

## ZIP layout

```
mailbox.zip
├── manifest.json              # required, package-level metadata
├── emails/
│   ├── <id>.json              # one JSON per email (see below)
│   └── ...
├── attachments/
│   ├── <id>/<filename>        # regular attachments, one folder per email id
│   │   └── report.pdf
│   └── ...
└── inline/
    ├── <id>/<content-id>      # inline (cid:) images, named by Content-ID without "cid:"
        └── logo.png
```

- `<id>` is any filesystem-safe string; it is the email's stable identity and the
  conversation grouping key. Use the same `<id>` prefix or an explicit
  `conversationId` in both JSONs to build threads.
- Binary files keep their real extension in the filename; the JSON declares the
  MIME type.

## manifest.json

```json
{
  "formatVersion": 1,
  "generator": "hand-authored",
  "created": "2026-12-10T12:00:00Z",
  "mailbox": {
    "name": "Demo Conference Mailbox"
  }
}
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `formatVersion` | int | yes | Must be `1`. |
| `generator` | string | no | Free text identifying what produced the package. |
| `created` | ISO-8601 string | no | Package creation time. |
| `mailbox.name` | string | no | Display name for the package. |

## emails/&lt;id&gt;.json

All times are ISO-8601; UTC recommended. Addresses in `"Name <a@b.c>"` form are split
automatically; plain `a@b.c` is also valid.

```json
{
  "id": "welcome-1",
  "conversationId": "welcome-thread",
  "subject": "Welcome to the conference",
  "location": "inbox",
  "starred": false,
  "unread": true,
  "time": "2026-12-08T09:30:00Z",
  "sender": "Proton Team <no-reply@proton.me>",
  "to": ["Ada Lovelace <ada@example.com>"],
  "cc": [],
  "bcc": [],
  "body": {
    "mimeType": "text/html",
    "content": "inline/<id>/... or a string",
    "contentFile": "body.html",
    "html": "<h1>Hi</h1><img src=\"cid:logo\">"
  },
    "attachments": [
    {
      "filename": "agenda.pdf",
      "mimeType": "application/pdf",
      "disposition": "attachment",
      "contentFile": "attachments/welcome-1/agenda.pdf"
    }
  ],
  "inlineImages": [
    {
      "contentId": "logo",
      "mimeType": "image/png",
      "contentFile": "inline/welcome-1/logo.png"
    }
  ],
  "headers": {
    "x-custom": "value"
  }
}
```

### Field reference

| Field | Type | Required | Default | Semantics |
|---|---|---|---|---|
| `id` | string | yes | — | Stable identity, dedup key on re-import |
| `conversationId` | string | no | `id` | Thread grouping: messages sharing a value form one conversation |
| `subject` | string | yes | — | Subject line |
| `location` | string | yes | — | One of `inbox, sent, drafts, trash, spam, archive, starred` |
| `starred` | bool | no | `false` | Star/flag state |
| `unread` | bool | no | `false` | Read/unread state |
| `time` | ISO-8601 | yes | — | Sent time, also used for sorting and list timestamps |
| `sender` / `to` / `cc` / `bcc` | string or array | yes for `sender`/`to` | `[]` | Participants, `"Name <addr>"` or bare address |
| `body.mimeType` | string | no | `text/html` | `text/html` or `text/plain` |
| `body.html` | string | no | `""` | Inline HTML/plain string content (mutually exclusive with `contentFile`) |
| `body.contentFile` | string | no | — | Path inside the ZIP with the body content; overrides `html` when present |
| `attachments[].filename` | string | yes | — | Displayed name |
| `attachments[].mimeType` | string | yes | — | e.g. `application/pdf`, `video/mp4` |
| `attachments[].disposition` | string | no | `attachment` | `attachment` or `inline` |
| `attachments[].contentFile` | string | yes | — | ZIP path of the binary |
| `inlineImages[].contentId` | string | yes | — | Matches `cid:...` in the HTML without the scheme |
| `inlineImages[].mimeType` | string | yes | — | e.g. `image/png` |
| `inlineImages[].contentFile` | string | yes | — | ZIP path of the image |
| `headers` | object | no | `{}` | Extra raw headers, shown in raw-header views |

### Authoring rules

1. **One JSON file per email** in `emails/`; the file name (minus `.json`) must equal the
   `id` field (importer re-validates and rewrites the mapping if they differ).
2. **Threads**: give each message in a thread the same `conversationId` (e.g.
   `thread-acme`) and increasing `time`. The importer orders by `time` within a
   conversation; `order` in the app is derived from `time`.
3. **Inline images**: `body.html` references `src="cid:contentId"`; the same
   `contentId` must exist under `inlineImages` with a matching file under `inline/`.
4. **Remote content**: remote `http(s)` images in `body.html` are left as-is. On render
   the app asks before loading remote content, exactly as it does for real messages;
   nothing is fetched at import time.
5. **Videos and big documents** go under `attachments/` with the right MIME type; the
   UI opens them via the device viewer from the local cache, exactly like real
   attachments.
6. **No network at import**: the importer reads only the ZIP. No network calls happen;
   no real mail operations can be triggered from imported data.
7. Re-importing an existing `id` **replaces** that email (update by identity), keeping
   the package editable by hand and re-importable.

## Export

Export writes this same layout: `manifest.json` (with `generator` set to
`"proton-mail-android-display"`), `emails/<id>.json` with all fields populated,
`attachments/<id>/<filename>` and `inline/<id>/<contentId>` for the binaries. A
hand-authored package can therefore be edited and imported again, and an exported
package can be re-imported after edits.
