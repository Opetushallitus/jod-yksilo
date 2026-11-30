FROM public.ecr.aws/aws-observability/adot-autoinstrumentation-java:v2.32.0 AS adot
FROM public.ecr.aws/amazoncorretto/amazoncorretto:25-al2023-headless AS baseimage

RUN :\
    && dnf -qy update \
    && dnf -qy upgrade \
    && dnf -qy install shadow-utils \
    && adduser --system app --shell /bin/false --home /opt/app \
    && dnf -qy remove shadow-utils \
    && dnf -qy clean all

# Telia RSA TLS Root CA v3 (used by api.ahtp.fi) is not yet in the Corretto truststore
# The checksum is the certificate's SHA-256 fingerprint, since the file is DER
ADD --link --checksum=sha256:d13db1294c45ebc6fc86c6bbf69fa29bdfe692dff7c713c243c7a956c6a2284c \
    https://cps.trust.telia.com/teliarsatlsrootcav3_self.cer /tmp/telia-rsa-tls-root-ca-v3.cer
RUN keytool -importcert -noprompt -cacerts -storepass changeit \
      -alias telia-rsa-tls-root-ca-v3 -file /tmp/telia-rsa-tls-root-ca-v3.cer \
    && rm /tmp/telia-rsa-tls-root-ca-v3.cer

FROM baseimage AS app

COPY build/libs/jod-yksilo*.jar /tmp/application.jar
RUN cd /tmp && java -Djarmode=tools -jar /tmp/application.jar extract

FROM baseimage

COPY --from=app --chmod=444 /tmp/application/lib /opt/app/lib
COPY --from=app --chmod=444 /tmp/application/application.jar /opt/app
COPY --from=adot --chmod=444 /javaagent.jar /opt/app/otel-javaagent.jar
RUN chmod +x /opt/app /opt/app/lib

USER app
WORKDIR /opt/app

ENV JAVAAGENT_OPTIONS="-javaagent:/opt/app/otel-javaagent.jar"
# For netty: https://github.com/netty/netty/wiki/Java-24-and-sun.misc.Unsafe#netty-42-and-unsafe
ENV NATIVE_OPTIONS="--enable-native-access=ALL-UNNAMED"
ENV JAVA_OPTIONS="-XX:MaxRAMPercentage=65 -XX:MaxMetaspaceSize=384m -XX:+UseCompactObjectHeaders -XX:+UseStringDeduplication"

ENTRYPOINT ["/bin/bash","-c","exec /usr/bin/java \
 $NATIVE_OPTIONS \
 $JAVAAGENT_OPTIONS \
 $JAVA_OPTIONS \
 -jar /opt/app/application.jar \"$@\"", "--"]

VOLUME ["/tmp"]
