FROM httpd:2.4
# WAS address for the /api proxy. The k8s Service "was" listens on 80; docker-compose overrides this.
ENV WAS_ORIGIN=http://was:80
COPY html/ /usr/local/apache2/htdocs/
RUN sed -i -e 's/^Listen 80$/Listen 8080/' -e 's/^#\(LoadModule proxy_module modules\/mod_proxy.so\)/\1/' -e 's/^#\(LoadModule proxy_http_module modules\/mod_proxy_http.so\)/\1/' /usr/local/apache2/conf/httpd.conf && echo 'Include conf/extra/proxy.conf' >> /usr/local/apache2/conf/httpd.conf
COPY proxy.conf /usr/local/apache2/conf/extra/proxy.conf
EXPOSE 8080
