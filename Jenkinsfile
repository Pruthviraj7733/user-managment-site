pipeline {
  agent any
  options {
    timestamps()
    disableConcurrentBuilds()
    buildDiscarder(logRotator(numToKeepStr: '10'))
    timeout(time: 30, unit: 'MINUTES')
    skipDefaultCheckout(true)
  }
  environment {
    APP_NAME = 'nexora-app'
    IMAGE_VERSION = "2.0.${BUILD_NUMBER}"
  }
  stages {
    stage('Checkout') {
      steps { checkout scm }
    }
    stage('Verify Tools') {
      steps { sh 'java -version && mvn -version && docker version && docker compose version && python3 --version' }
    }
    stage('Build and Unit Tests') {
      steps { sh 'mvn -B -ntp clean verify' }
      post { always { junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml' } }
    }
    stage('Archive WAR') {
      steps { archiveArtifacts artifacts: 'target/nexora.war', fingerprint: true }
    }
    stage('Build Docker Image') {
      steps {
        sh 'docker build --progress=plain -t "$APP_NAME:$IMAGE_VERSION" .'
      }
    }
    stage('Inspect Image') {
      steps { sh 'docker image inspect "$APP_NAME:$IMAGE_VERSION" && docker run --rm --entrypoint id "$APP_NAME:$IMAGE_VERSION"' }
    }
    stage('HRMS integration') {
      steps { sh 'bash scripts/ci-test.sh "$APP_NAME:$IMAGE_VERSION"' }
    }
  }
  post { success { echo 'Nexora build succeeded.' } failure { echo 'Nexora build failed. Inspect stage logs.' } cleanup { deleteDir() } }
}
