MyBatis JPetStore
=================

[![Java CI](https://github.com/mybatis/jpetstore-6/actions/workflows/ci.yaml/badge.svg)](https://github.com/mybatis/jpetstore-6/actions/workflows/ci.yaml)
[![Container Support](https://github.com/mybatis/jpetstore-6/actions/workflows/support.yaml/badge.svg)](https://github.com/mybatis/jpetstore-6/actions/workflows/support.yaml)
[![Coverage Status](https://coveralls.io/repos/github/mybatis/jpetstore-6/badge.svg?branch=master)](https://coveralls.io/github/mybatis/jpetstore-6?branch=master)
[![License](https://img.shields.io/:license-apache-brightgreen.svg)](https://www.apache.org/licenses/LICENSE-2.0.html)

![mybatis-jpetstore](https://mybatis.org/images/mybatis-logo.png)

JPetStore 6 is a full web application built on top of MyBatis 3, Spring Boot 3 and Spring MVC.

> **Phase A modernization completed 2026-05-27** — the original Stripes + WAR + cargo-maven setup
> has been replaced with Spring Boot 3, Spring MVC 6, jakarta namespace, and a fat-jar runtime.
> See `docs/` for the full BMAD-METHOD trail (brief, PRD, architecture, stories).

Essentials
----------

* [See the docs](http://www.mybatis.org/jpetstore-6)

## Run the application

- Clone this repository

  ```
  $ git clone https://github.com/mybatis/jpetstore-6.git
  ```

- Build the fat-jar

  ```
  $ cd jpetstore-6
  $ ./mvnw clean package
  ```

- Run it

  ```
  $ java -jar target/jpetstore.jar
  ```

- Visit `http://localhost:8080/jpetstore/`
- Press Ctrl-C to stop.

## Run on Docker

```
docker build . -t jpetstore
docker run -p 8080:8080 jpetstore
```

or with Docker Compose:

```
docker compose up -d
```

## Try integration tests

```
$ ./mvnw clean verify
```

> Note: the Selenide browser-based screen-transition tests in `ScreenTransitionIT` are now Spring
> Boot tests that start the app on the test port. They require a working browser driver on the
> classpath (`htmlunit3-driver` is provided).

## Other versions that you may want to know about

- JPetstore on top of Spring, Spring MVC, MyBatis 3, and Spring Security https://github.com/making/spring-jpetstore
- JPetstore with Vaadin and Spring Boot with Java Config https://github.com/igor-baiborodine/jpetstore-6-vaadin-spring-boot
- JPetstore on MyBatis Spring Boot Starter https://github.com/kazuki43zoo/mybatis-spring-boot-jpetstore
