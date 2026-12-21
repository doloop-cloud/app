# 베이스 이미지는 digest 로 고정한다. 같은 소스 → 같은 이미지 digest (재현 가능한 빌드). 올릴 때는 태그와 digest 를 함께 바꾼다
FROM httpd:2.4@sha256:b331fa0fc25d9362650f51e6476c6438c3d6964692341e29c1fb5e519c1ad376
# WAS address for the /api proxy. The k8s Service "was" listens on 80; docker-compose overrides this.
ENV WAS_ORIGIN=http://was:80
COPY html/ /usr/local/apache2/htdocs/
RUN sed -i -e 's/^Listen 80$/Listen 8080/' -e 's/^#\(LoadModule proxy_module modules\/mod_proxy.so\)/\1/' -e 's/^#\(LoadModule proxy_http_module modules\/mod_proxy_http.so\)/\1/' /usr/local/apache2/conf/httpd.conf && echo 'Include conf/extra/proxy.conf' >> /usr/local/apache2/conf/httpd.conf
COPY proxy.conf /usr/local/apache2/conf/extra/proxy.conf
EXPOSE 8080
