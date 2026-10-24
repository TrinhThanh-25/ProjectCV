Place the production domain's TLS certificate chain and private key here:

- `fullchain.pem`: PEM certificate including the intermediate chain.
- `privkey.pem`: matching PEM private key.

These files are mounted read-only by `compose.prod.yml`. Nginx requires both
before startup. Obtain a certificate for the deployment domain and renew it
before expiration; reload Nginx after replacing the files.

Never commit certificates or private keys. This directory contains no generated
or placeholder certificate.
