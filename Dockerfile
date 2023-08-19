FROM openjdk:8
WORKDIR ./
ADD target/sdd-online-system-1.0-SNAPSHOT.jar ./
EXPOSE 8090
ENTRYPOINT ["java","-jar","springboot-car-1.0-SNAPSHOT.jar"]