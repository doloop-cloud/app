# 베이스 이미지는 digest 로 고정한다. 같은 소스 → 같은 이미지 digest (재현 가능한 빌드). 올릴 때는 태그와 digest 를 함께 바꾼다
# Build the executable JAR and extract Spring Boot layers.
FROM maven:3.9.11-eclipse-temurin-21@sha256:6fdc855a6ed81d288ca7ca37ac6ff5e9308b612485c0801d70b25a858c83d237 AS build
# jar 안 파일 시각을 고정한다 (CI 가 build-arg 로 넘긴다. 기본값 315532802 = 1980-01-01, zip 이 표현할 수 있는 가장 이른 시각)
ARG SOURCE_DATE_EPOCH=315532802
WORKDIR /build
COPY pom.xml ./pom.xml
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package -DskipTests -Dproject.build.outputTimestamp=${SOURCE_DATE_EPOCH}
RUN java -Djarmode=tools -jar target/petclinic.jar extract --layers --destination extracted

# Only the extracted runtime files are copied into the final JRE image.
FROM eclipse-temurin:21-jre-noble@sha256:24993b031606539deb2743c4623a63285995177fcabbf8f99378a241dddab5f7
WORKDIR /app
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/petclinic.jar"]
