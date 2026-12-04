/* Lanceur de secours : équivalent de l'exécutable « python ». Compilé seulement si le build de
   CPython n'a pas produit bin/python3. */
#include <Python.h>

int main(int argc, char **argv) {
    return Py_BytesMain(argc, argv);
}
