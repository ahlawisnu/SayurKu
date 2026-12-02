#!/usr/bin/env python3
"""
Upload the SayurKu release-signing credentials as GitHub Actions secrets.

Why a script: repository secrets must be encrypted with the repository's
public key (libsodium sealed box) before they are sent to the API, which is
tedious to do by hand.

Requirements
------------
  pip install pynacl

A token with write access is required. For a *fine-grained* PAT, the token
must have, under Repository permissions:
    Secrets            -> Read and write
    Variables          -> Read and write   (optional, for workflow dispatch)
    Actions            -> Read and write   (optional, to trigger runs)
    Contents           -> Read and write   (to read the repo)
A classic PAT needs the `repo` and `workflow` scopes.

Usage
-----
  export GITHUB_TOKEN=github_pat_...
  python3 scripts/set-github-secrets.py

Options:
  --repo     owner/name            (default: ahlawisnu/SayurKu)
  --keystore path/to/release.jks   (default: keystore/sayurku-release.jks)
  --alias    key alias             (default: sayurku)
  --password keystore password     (default: prompt, or $SAYURKU_PASSWORD)
"""

import argparse
import base64
import getpass
import json
import os
import sys
import urllib.error
import urllib.request


def api(method, url, token, payload=None):
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header('Authorization', 'Bearer ' + token)
    req.add_header('Accept', 'application/vnd.github+json')
    req.add_header('X-GitHub-Api-Version', '2022-11-28')
    if data:
        req.add_header('Content-Type', 'application/json')
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            body = resp.read().decode()
            return resp.status, (json.loads(body) if body.strip() else {})
    except urllib.error.HTTPError as e:
        body = e.read().decode()
        try:
            body = json.loads(body)
        except ValueError:
            pass
        return e.code, body


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--repo', default='ahlawisnu/SayurKu')
    ap.add_argument('--keystore', default='keystore/sayurku-release.jks')
    ap.add_argument('--alias', default='sayurku')
    ap.add_argument('--password', default=os.environ.get('SAYURKU_PASSWORD'))
    args = ap.parse_args()

    token = os.environ.get('GITHUB_TOKEN') or os.environ.get('GH_TOKEN')
    if not token:
        sys.exit('ERROR: set GITHUB_TOKEN (or GH_TOKEN) first.')

    if not os.path.isfile(args.keystore):
        sys.exit('ERROR: keystore not found: %s' % args.keystore)

    password = args.password
    if not password:
        password = getpass.getpass('Keystore password: ')

    try:
        from nacl import encoding, public
    except ImportError:
        sys.exit('ERROR: pynacl missing. Install it with:  pip install pynacl')

    # 1. Fetch the repository public key used to seal secret values.
    status, pub = api('GET',
                      'https://api.github.com/repos/%s/actions/secrets/public-key' % args.repo,
                      token)
    if status != 200:
        sys.exit('ERROR: cannot read public key (HTTP %s): %s\n'
                 'Your token most likely lacks the Secrets permission.' % (status, pub))

    pk = public.PublicKey(pub['key'].encode(), encoding.Base64Encoder())
    box = public.SealedBox(pk)
    key_id = pub['key_id']

    ks_b64 = base64.b64encode(open(args.keystore, 'rb').read()).decode('ascii')

    secrets = {
        'SAYURKU_KEYSTORE_BASE64': ks_b64,
        'SAYURKU_STORE_PASSWORD': password,
        'SAYURKU_KEY_ALIAS': args.alias,
        'SAYURKU_KEY_PASSWORD': password,
    }

    # 2. Encrypt and upload each secret.
    ok = True
    for name, value in secrets.items():
        enc = base64.b64encode(box.encrypt(value.encode())).decode('ascii')
        status, body = api(
            'PUT',
            'https://api.github.com/repos/%s/actions/secrets/%s' % (args.repo, name),
            token,
            {'encrypted_value': enc, 'key_id': key_id},
        )
        if status in (201, 204):
            print('  OK      %s' % name)
        else:
            ok = False
            print('  FAILED  %s  (HTTP %s) %s' % (name, status, body))

    if ok:
        print('\nAll secrets stored. Re-run the workflow (or push a commit) to build a signed APK.')
    else:
        print('\nSome secrets failed. Check the token permissions.')
        sys.exit(1)


if __name__ == '__main__':
    main()
