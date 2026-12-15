#!/bin/sh
set -eu
if [ -s /server/server.key ] && [ -s /server/server.crt ] && [ -s /client/ca.crt ]; then exit 0; fi
apk add --no-cache openssl
umask 077
cd /tmp

openssl req -x509 -newkey rsa:2048 -nodes -days 365 -keyout ca.key -out ca.crt -subj '/CN=GovTech Demo CA'
openssl req -newkey rsa:2048 -nodes -keyout server.key -out server.csr -subj '/CN=server'
printf 'subjectAltName=DNS:server\nextendedKeyUsage=serverAuth\n' > ext.cnf
openssl x509 -req -in server.csr -CA ca.crt -CAkey ca.key -CAcreateserial -out server.crt -days 365 -extfile ext.cnf
cp server.key server.crt /server/; cp ca.crt /client/
chown 10001:10001 /server/server.key
chmod 600 /server/server.key
chmod 644 /server/server.crt /client/ca.crt
rm -f ca.key server.key
