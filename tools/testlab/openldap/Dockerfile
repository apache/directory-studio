# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#   http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.

# OpenLDAP test server for the integration tests. The base image is pinned by version and digest;
# Dependabot proposes updates.
FROM osixia/openldap:2.6.15@sha256:b804ae8b3f3e50be7315916e929ad7b21897a2f7eb3a482096967f509c61d264

USER root

# The image ships only the PLAIN and ANONYMOUS SASL mechanisms; the tests also use CRAM-MD5,
# DIGEST-MD5 and GSSAPI. DIGEST-MD5 needs RC4 and DES from the OpenSSL 3 legacy provider, which
# openssl-legacy.cnf enables; without it slapd fails to init the cipher and can crash. TLS needs a
# certificate; a self-signed one is enough, the tests accept any certificate.
RUN apk add --no-cache cyrus-sasl-crammd5 cyrus-sasl-digestmd5 cyrus-sasl-gssapiv2 openssl \
  && cd /container/services/openldap/assets/certs \
  && openssl req -x509 -newkey rsa:2048 -nodes -days 36500 -subj "/CN=openldap.example.com" \
       -addext "subjectAltName=DNS:openldap.example.com" -keyout tls.key -out tls.crt \
  && cp tls.crt ca.crt \
  && chown ldap:ldap tls.key tls.crt ca.crt \
  && apk del openssl

COPY openssl-legacy.cnf /etc/ssl/openssl-legacy.cnf

USER ldap

# Fixed test credentials, as the tests expect: cn=admin,dc=example,dc=org / admin and
# cn=admin,cn=config / config (salted SHA-1 hashes, generated with slappasswd). The password modify
# extended operation hashes new passwords with {SSHA} as in OpenLDAP 1.x images; Studio cannot verify
# the image's default {ARGON2}.
ENV OPENLDAP_BOOTSTRAP_SUFFIX="dc=example,dc=org" \
    OPENLDAP_BOOTSTRAP_FRONTEND_PASSWORD_HASH="{SSHA}" \
    OPENLDAP_BOOTSTRAP_DATA_ROOT_PASSWORD_HASHED="{SSHA}gHgwcR0E0tI+L222B+rCppGsgutb1eHP" \
    OPENLDAP_BOOTSTRAP_CONFIG_ROOT_PASSWORD_HASHED="{SSHA}NuZn6/k85HZIAudOtkrzs8OlVQwdVDb6" \
    OPENLDAP_BOOTSTRAP_TLS=true \
    OPENLDAP_BOOTSTRAP_TLS_VERIFY_CLIENT=never \
    OPENSSL_CONF=/etc/ssl/openssl-legacy.cnf
