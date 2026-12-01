FROM flink:1.20-java17

ARG HUDI_VERSION=1.0.2
ARG HADOOP_VERSION=3.3.6
ARG MVN=https://repo1.maven.org/maven2

# Hudi bundle + Hadoop (client API/runtime shaded) + S3A cho MinIO
ADD ${MVN}/org/apache/hudi/hudi-flink1.20-bundle/${HUDI_VERSION}/hudi-flink1.20-bundle-${HUDI_VERSION}.jar /opt/flink/lib/
ADD ${MVN}/org/apache/hadoop/hadoop-client-api/${HADOOP_VERSION}/hadoop-client-api-${HADOOP_VERSION}.jar /opt/flink/lib/
ADD ${MVN}/org/apache/hadoop/hadoop-client-runtime/${HADOOP_VERSION}/hadoop-client-runtime-${HADOOP_VERSION}.jar /opt/flink/lib/
ADD ${MVN}/org/apache/hadoop/hadoop-aws/${HADOOP_VERSION}/hadoop-aws-${HADOOP_VERSION}.jar /opt/flink/lib/
ADD ${MVN}/com/amazonaws/aws-java-sdk-bundle/1.12.367/aws-java-sdk-bundle-1.12.367.jar /opt/flink/lib/
ADD ${MVN}/commons-logging/commons-logging/1.2/commons-logging-1.2.jar /opt/flink/lib/
ADD ${MVN}/org/apache/flink/flink-sql-connector-hive-3.1.3_2.12/1.20.5/flink-sql-connector-hive-3.1.3_2.12-1.20.5.jar /opt/flink/lib/
RUN chmod 644 /opt/flink/lib/*.jar
