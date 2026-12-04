#!/bin/sh
set -eu
javac infrai_auth_client.java media_delivery_service.java media_delivery_test.java
if [ "${1:-run}" = "test" ]; then
  java media_delivery_test
else
  java media_delivery_service
fi
