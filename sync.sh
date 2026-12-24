#!/bin/sh
# Copia el código a una ruta corta y sin acentos: Gradle no compila en rutas con "ó" ni muy largas.
robocopy "$(cygpath -w "$(dirname "$0")")" 'C:\AndroidDev\build' //E //XD .git node_modules .gradle build dist .claude docs assets_gen //NFL //NDL //NJH //NJS //NP
[ $? -lt 8 ]
