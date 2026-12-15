# Missão Tello 3D: o site e o back end em Java, usando as classes do trabalho que estão em src/
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY src/ src/
COPY site/ServidorTello.java site/
RUN javac -encoding UTF-8 -d out src/*.java site/ServidorTello.java

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/out out/
COPY site/index.html index.html
EXPOSE 80
# a Vercel usa a porta 80, ou a da variável PORT
CMD ["sh", "-c", "exec java -XX:TieredStopAtLevel=1 -cp out ServidorTello --pagina index.html --publico --porta ${PORT:-80}"]
