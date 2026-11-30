/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
pipeline {
  agent none
  options {
    buildDiscarder(logRotator(numToKeepStr: '10'))
    timeout(time: 8, unit: 'HOURS')
  }
  triggers {
    cron('@weekly')
    pollSCM('@daily')
  }
  stages {
    stage ('Debug') {
      options {
        timeout(time: 1, unit: 'HOURS')
        retry(2)
      }
      agent {
        label 'ubuntu'
      }
      steps {
        script {
          inTestLab({ sh 'env; ps aux' })
        }
      }
      post {
        always {
          deleteDir()
        }
      }
    }
    stage ('Build and Test') {
      parallel {
        stage ('Linux Java 21') {
          options {
            timeout(time: 4, unit: 'HOURS')
            retry(2)
          }
          agent {
            label 'ubuntu'
          }
          steps {
            script {
              // The Jenkins user has no home directory in the build image, so point HOME and the JVMs'
              // user.home to a writable directory. The UI tests need a window manager: run them on a
              // private Xvfb display with metacity.
              inTestLab({ sh '''
                export HOME=/tmp/home JAVA_TOOL_OPTIONS=-Duser.home=/tmp/home
                ./mvnw -B -V -U -f pom-first.xml clean install
                xvfb-run -a -s "-screen 0 1920x1200x24" dbus-run-session -- sh -c 'metacity --sm-disable --replace & sleep 2; exec ./mvnw -B -V clean install -Dorg.eclipse.swtbot.search.timeout=20000 -Denable-ui-tests'
              ''' })
            }
          }
          post {
            always {
              junit '**/target/surefire-reports/*.xml'
              archiveArtifacts artifacts:'product/target/products/*.zip,product/target/products/*.tar.gz,tests/test.integration.ui/screenshots/*', allowEmptyArchive:true
              deleteDir()
            }
          }
        }
        stage ('Windows Java 21') {
          options {
            timeout(time: 4, unit: 'HOURS')
            retry(2)
          }
          agent {
            label 'Windows'
          }
          steps {
            bat '''
            rmdir /S /Q F:\\hudson\\m2_repository\\p2\\osgi\\bundle\\org.apache.directory.api.ldap.model
            set JAVA_HOME=F:\\jenkins\\tools\\java\\latest21
            set MAVEN_OPTS="-Xmx512m"
            call mvnw.cmd -V -U -f pom-first.xml clean install
            call mvnw.cmd -V clean install -Dorg.eclipse.swtbot.search.timeout=20000 -Denable-ui-tests
            '''
          }
          post {
            always {
              junit '**/target/surefire-reports/*.xml'
              archiveArtifacts artifacts:'tests/test.integration.ui/screenshots/*', allowEmptyArchive:true
              deleteDir()
            }
          }
        }
      }
    }
  }
  post {
    failure {
      mail to: 'notifications@directory.apache.org',
      subject: "Jenkins pipeline failed: ${currentBuild.fullDisplayName}",
      body: "Jenkins build URL: ${env.BUILD_URL}"
    }
    fixed {
      mail to: 'notifications@directory.apache.org',
      subject: "Jenkins pipeline fixed: ${currentBuild.fullDisplayName}",
      body: "Jenkins build URL: ${env.BUILD_URL}"
    }
  }
}

def inTestLab(Closure action){
  // All images are built from Dockerfiles in tools/testlab that pin their base images by digest, so a
  // new upstream image cannot change the test lab unnoticed; Dependabot proposes the updates.
  def buildImage = docker.build('directory-studio-build', 'tools/testlab/build-image')
  def kerbyImage = docker.build('directory-studio-kerby', 'tools/testlab/kerby')
  def openldapImage = docker.build('directory-studio-openldap', 'tools/testlab/openldap')
  def fedora389dsImage = docker.build('directory-studio-389ds', 'tools/testlab/389ds')
  kerbyImage.withRun('-h kerby.example.com -v $(pwd)/tools/testlab/kerby-data:/kerby-data') { kerby ->
    openldapImage.withRun('-h openldap.example.com -v $(pwd)/tools/testlab/ldap.keytab:/etc/krb5.keytab -v $(pwd)/tools/testlab/krb5.conf:/etc/krb5.conf') { openldap ->
      fedora389dsImage.withRun('-h fedora389ds.example.com -v $(pwd)/tools/testlab/ldap.keytab:/etc/krb5.keytab -v $(pwd)/tools/testlab/krb5.conf:/etc/krb5.conf') { fedora389ds ->
        buildImage.inside("-v ${env.WORKSPACE}/tools/testlab/krb5.conf:/etc/krb5.conf --link=${kerby.id}:kerby.example.com --link=${openldap.id}:openldap.example.com -e OPENLDAP_HOST=openldap.example.com -e OPENLDAP_PORT=3890 -e OPENLDAP_PORT_SSL=6360 --link=${fedora389ds.id}:fedora389ds.example.com -e FEDORA_389DS_HOST=fedora389ds.example.com -e FEDORA_389DS_PORT=3389 -e FEDORA_389DS_PORT_SSL=3636") {
          action()
        }
      }
    }
  }
}
