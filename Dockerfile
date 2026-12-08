# 한잔페어링 배포용 Dockerfile — 화면(React)과 서버(Spring Boot)를 하나로 묶어서 실행
#  Render 등에서 저장소를 연결하면 이 파일을 보고 알아서 빌드·실행해요.
#  내 컴퓨터에서 확인:  docker build -t hanjan .  →  docker run -p 8080:8080 --env-file backend/.env hanjan

# ---------- 1단계: React 화면 빌드 (frontend/dist 생성) ----------
FROM node:20-alpine AS web
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ---------- 2단계: 화면을 넣어서 Spring Boot jar 만들기 ----------
FROM eclipse-temurin:17-jdk AS server
WORKDIR /app/backend
# 라이브러리 내려받기를 먼저 해 두면 코드만 바꿨을 때 다시 받지 않아 빌드가 빨라짐
COPY backend/gradlew backend/build.gradle backend/settings.gradle ./
COPY backend/gradle ./gradle
# 윈도우에서 올린 gradlew는 줄바꿈(CRLF) 때문에 리눅스에서 실행이 안 될 수 있어서 고침
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null || true
COPY backend/src ./src
# 빌드한 화면을 Spring Boot의 static 폴더로 → 서버가 화면 파일도 같이 보여줌
COPY --from=web /app/frontend/dist ./src/main/resources/static
RUN ./gradlew --no-daemon bootJar -x test

# ---------- 3단계: 실행 ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=server /app/backend/build/libs/*.jar app.jar
# H2 DB 파일 위치: /app/data (데이터를 남기려면 호스팅에서 이 경로에 디스크를 연결)
RUN mkdir -p /app/data
ENV SPRING_PROFILES_ACTIVE=prod
# Render 무료 플랜(메모리 512MB)에 맞춘 JVM 설정
#  MaxRAMPercentage=60   : 힙을 메모리의 60%로 (나머지는 메타스페이스·스레드·코드 캐시 몫)
#  UseSerialGC           : 메모리를 가장 적게 쓰는 GC (CPU가 적은 환경에 맞음)
#  Xss512k               : 스레드 하나당 스택 크기 줄이기
#  TieredStopAtLevel=1   : 시작할 때 컴파일 부담을 줄여 빨리 켜지게
#  ReservedCodeCacheSize / MaxMetaspaceSize : 코드 캐시·클래스 정보가 쓰는 메모리 상한
#  ExitOnOutOfMemoryError : 메모리가 부족하면 로그에 이유를 남기고 종료 (원인 확인용)
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -XX:MaxMetaspaceSize=160m -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
