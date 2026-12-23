FROM eclipse-temurin:26-jdk

ADD /ci/sources.list /etc/apt/sources.list
# RUN echo "Acquire::http::Pipeline-Depth \"0\";" > /etc/apt/apt.conf.d/99nopipelining

VOLUME /tmp
RUN chmod 777 /tmp

WORKDIR /home
ADD /target/*.jar /home/app.jar
ADD /ci/entrypoint.sh entrypoint.sh
RUN chmod +x entrypoint.sh
ENTRYPOINT  ["/home/entrypoint.sh"]
