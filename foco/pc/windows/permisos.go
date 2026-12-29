//go:build windows

package main

import (
	"errors"
	"os"

	"golang.org/x/sys/windows"
)

const (
	// SYSTEM y administradores, todo. Quien tiene la sesión abierta (IU) solo
	// pasa por la carpeta y se conecta al socket: conectar pide FILE_WRITE_DATA.
	sddlCarpeta = "O:BAD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;;0x1000a0;;;IU)"
	sddlSocket  = "D:P(A;;FA;;;SY)(A;;FA;;;BA)(A;;0x100002;;;IU)"
)

// proteger sustituye los permisos de ruta, y su dueño si sddl lo dice.
func proteger(ruta, sddl string) error {
	sd, err := windows.SecurityDescriptorFromString(sddl)
	if err != nil {
		return err
	}
	dacl, _, err := sd.DACL()
	if err != nil {
		return err
	}
	var que windows.SECURITY_INFORMATION = windows.DACL_SECURITY_INFORMATION | windows.PROTECTED_DACL_SECURITY_INFORMATION
	dueño, _, err := sd.Owner()
	if err == nil && dueño != nil {
		que |= windows.OWNER_SECURITY_INFORMATION
	}
	return windows.SetNamedSecurityInfo(ruta, windows.SE_FILE_OBJECT, que, dueño, nil, dacl, nil)
}

// prepararCarpeta la crea si falta. ProgramData es de todos: si alguien ha
// puesto antes un enlace con ese nombre, no se sigue.
func prepararCarpeta(ruta, sddl string) error {
	if err := os.Mkdir(ruta, 0o700); err != nil && !errors.Is(err, os.ErrExist) {
		return err
	}
	nombre, err := windows.UTF16PtrFromString(ruta)
	if err != nil {
		return err
	}
	atributos, err := windows.GetFileAttributes(nombre)
	if err != nil {
		return err
	}
	if atributos&windows.FILE_ATTRIBUTE_DIRECTORY == 0 || atributos&windows.FILE_ATTRIBUTE_REPARSE_POINT != 0 {
		return errors.New(ruta + " no es una carpeta normal")
	}
	return proteger(ruta, sddl)
}
