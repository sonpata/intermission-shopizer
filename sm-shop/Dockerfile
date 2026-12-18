FROM eclipse-temurin:11-jre
RUN useradd --system --create-home --home-dir /opt/app shopizer
WORKDIR /opt/app
# No database is bundled: the demo database contains an administrator with a known password.
# An empty database is initialized at the first start with SHOPIZER_ADMIN_PASSWORD.
COPY --chown=shopizer target/shopizer.jar /opt/app/
COPY --chown=shopizer ./files /opt/app/files
USER shopizer
EXPOSE 8080
CMD ["java", "-jar", "/opt/app/shopizer.jar"]
