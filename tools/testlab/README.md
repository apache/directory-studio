# Test Lab

## Host preparation

To be able to access the services with their FQDN add aliases to the `/etc/hosts`. 
Note that this is a hack rather than a proper solution.

```
/etc/hosts:
127.0.0.100     kerby.example.com
127.0.0.101     openldap.example.com
127.0.0.102     fedora389ds.example.com
```

## Images

Each server is built from a Dockerfile in this directory, which pins its base image by version and digest:

- `kerby`: Docker image `coheigea/kerby`, source at https://github.com/coheigea/testcases/tree/master/apache/docker/kerby.
- `openldap`: `osixia/openldap` 2.x, plus the CRAM-MD5, DIGEST-MD5 and GSSAPI SASL plugins, a self-signed certificate and the test credentials.
- `389ds`: `quay.io/389ds/dirsrv:c9s`, which starts the server and creates the `dc=example,dc=org` backend.
- `build-image`: the image the Jenkins pipeline builds and tests in.

Dependabot proposes updates of the base images. Build the images first:

```
docker build -t directory-studio-kerby tools/testlab/kerby
docker build -t directory-studio-openldap tools/testlab/openldap
docker build -t directory-studio-389ds tools/testlab/389ds
docker build -t directory-studio-build tools/testlab/build-image
```

## Apache Kerby as Kerberos KDC

Start the Kerby server

```
docker run -it --rm --name kerby -h kerby.example.com -u $(id -u):$(id -g) -p 60088:60088/tcp -p 60088:60088/udp -v $(pwd)/tools/testlab/kerby-data:/kerby-data directory-studio-kerby
```

Initial creation of service accounts and keytabs:

```
docker exec -it kerby bash
stty rows 24 columns 80
sh bin/kadmin.sh /kerby-data/conf/ -k /kerby-data/keytabs/admin.keytab

addprinc -pw secret hnelson@EXAMPLE.COM

addprinc -pw randall ldap/openldap.example.com@EXAMPLE.COM
ktadd -k /kerby-data/keytabs/ldap.keytab ldap/openldap.example.com@EXAMPLE.COM
addprinc -pw randall ldap/fedora389ds.example.com@EXAMPLE.COM
ktadd -k /kerby-data/keytabs/ldap.keytab ldap/fedora389ds.example.com@EXAMPLE.COM
```

## OpenLDAP

```
docker run -it --rm --name openldap -h openldap.example.com -p 20389:3890 -p 20636:6360 -v $(pwd)/tools/testlab/ldap.keytab:/etc/krb5.keytab -v $(pwd)/tools/testlab/krb5.conf:/etc/krb5.conf directory-studio-openldap
```

## Fedora 389ds

```
docker run -it --rm --name fedora389ds -h fedora389ds.example.com -p 21389:3389 -p 21636:3636 -v $(pwd)/tools/testlab/ldap.keytab:/etc/krb5.keytab -v $(pwd)/tools/testlab/krb5.conf:/etc/krb5.conf directory-studio-389ds
```

## Usage

### GSSAPI authentication

```
export KRB5_CONFIG=$(pwd)/tools/testlab/krb5.conf
echo "secret" | kinit hnelson
ldapwhoami -H ldap://openldap.example.com:20389 -Y GSSAPI -N
ldapwhoami -H ldap://fedora389ds.example.com:21389 -Y GSSAPI -N
```

### UI integration tests

The Jenkins pipeline runs the build in the `build-image` image like this:

```
docker run -it --rm --init \
    -u $(id -u):$(id -g) \
    -e HOME=/tmp/home -e JAVA_TOOL_OPTIONS=-Duser.home=/tmp/home \
    -v ~/.m2:/tmp/home/.m2 \
    -v $(pwd):/home/hnelson/project \
    -w /home/hnelson/project \
    -v $(pwd)/tools/testlab/krb5.conf:/etc/krb5.conf \
    --link=kerby:kerby.example.com \
    --link=openldap:openldap.example.com -e OPENLDAP_HOST=openldap.example.com -e OPENLDAP_PORT=3890 -e OPENLDAP_PORT_SSL=6360 \
    --link=fedora389ds:fedora389ds.example.com -e FEDORA_389DS_HOST=fedora389ds.example.com -e FEDORA_389DS_PORT=3389 -e FEDORA_389DS_PORT_SSL=3636 \
    directory-studio-build sh -c "./mvnw -V -f pom-first.xml clean install && xvfb-run -a -s '-screen 0 1920x1200x24' dbus-run-session -- sh -c 'metacity --sm-disable --replace & sleep 2; exec ./mvnw -V clean install -Denable-ui-tests'"
```
