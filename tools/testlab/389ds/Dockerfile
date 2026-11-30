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

# 389 Directory Server for the integration tests. The CentOS Stream 9 based image ships the
# CRAM-MD5, DIGEST-MD5 and GSSAPI SASL plugins, so nothing is installed at start. The image is
# only published under the c9s and latest tags, so it is pinned by digest; Dependabot proposes a
# new digest when the tag changes.
FROM quay.io/389ds/dirsrv:c9s@sha256:40b6cd8370de9ed2856262c5f8a675aeb84c17cf9f7f6957fe7cc8d88988004a

ENV DS_DM_PASSWORD=admin

# Start the server, wait until it is up, then create the dc=example,dc=org backend the tests use.
CMD ["bash", "-c", "set -m; /usr/libexec/dirsrv/dscontainer -r & while ! /usr/libexec/dirsrv/dscontainer -H; do sleep 5; done; sleep 5; /usr/sbin/dsconf localhost backend create --suffix dc=example,dc=org --be-name example; fg"]
