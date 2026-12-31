.PHONY: build run test package

build:
	mvn clean package

test:
	mvn test

run:
	mvn spring-boot:run -Dspring-boot.run.arguments="--gateway=data/sample_gateway.csv --ledger=data/sample_ledger.csv"

eval:
	mvn test
