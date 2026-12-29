//go:build windows

package main

import (
	"errors"
	"fmt"
	"os"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
)

const (
	// SYSTEM y administradores, todo. Quien tiene la sesión abierta (IU) solo
	// pasa por la carpeta y se conecta al socket: conectar pide FILE_WRITE_DATA.
	sddlCarpeta = "O:BAD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;;0x1000a0;;;IU)"
	sddlSocket  = "D:P(A;;FA;;;SY)(A;;FA;;;BA)(A;;0x100002;;;IU)"
)

// proteger sustituye los permisos de ruta.
func proteger(ruta, sddl string) error {
	sd, err := windows.SecurityDescriptorFromString(sddl)
	if err != nil {
		return err
	}
	dacl, _, err := sd.DACL()
	if err != nil {
		return err
	}
	return windows.SetNamedSecurityInfo(ruta, windows.SE_FILE_OBJECT, soloEstos, nil, nil, dacl, nil)
}

const soloEstos = windows.DACL_SECURITY_INFORMATION | windows.PROTECTED_DACL_SECURITY_INFORMATION

// prepararCarpeta la crea ya con sus permisos y su dueño. ProgramData es de
// todos: si alguien ha creado antes una con ese nombre, no se usa ni se borra,
// se aparta con lo que lleve dentro.
func prepararCarpeta(ruta, sddl string) error {
	sd, err := windows.SecurityDescriptorFromString(sddl)
	if err != nil {
		return err
	}
	nombre, err := windows.UTF16PtrFromString(ruta)
	if err != nil {
		return err
	}
	con := windows.SecurityAttributes{SecurityDescriptor: sd}
	con.Length = uint32(unsafe.Sizeof(con))
	for range 3 {
		if err = windows.CreateDirectory(nombre, &con); !errors.Is(err, windows.ERROR_ALREADY_EXISTS) {
			return err
		}
		nuestra, err := recuperar(nombre, sd)
		if nuestra || err != nil {
			return err
		}
		if err := os.Rename(ruta, fmt.Sprintf("%s.%d", ruta, time.Now().UnixNano())); err != nil {
			return err
		}
	}
	return err // alguien la crea una y otra vez
}

// recuperar vuelve a poner los permisos de sd a la carpeta, si su dueño es el
// de sd. Todo con el mismo manejador, que no sigue enlaces: así no se puede
// cambiar la carpeta por otra cosa entre que se mira y se toca.
func recuperar(nombre *uint16, sd *windows.SECURITY_DESCRIPTOR) (nuestra bool, err error) {
	h, err := windows.CreateFile(nombre, windows.READ_CONTROL|windows.WRITE_DAC,
		windows.FILE_SHARE_READ|windows.FILE_SHARE_WRITE|windows.FILE_SHARE_DELETE, nil, windows.OPEN_EXISTING,
		windows.FILE_FLAG_BACKUP_SEMANTICS|windows.FILE_FLAG_OPEN_REPARSE_POINT, 0)
	if errors.Is(err, windows.ERROR_ACCESS_DENIED) {
		return false, nil // la nuestra nos deja
	}
	if err != nil {
		return false, err
	}
	defer windows.CloseHandle(h)
	var info windows.ByHandleFileInformation
	if err := windows.GetFileInformationByHandle(h, &info); err != nil {
		return false, err
	}
	if info.FileAttributes&windows.FILE_ATTRIBUTE_DIRECTORY == 0 || info.FileAttributes&windows.FILE_ATTRIBUTE_REPARSE_POINT != 0 {
		return false, errors.New(windows.UTF16PtrToString(nombre) + " no es una carpeta normal")
	}
	actual, err := windows.GetSecurityInfo(h, windows.SE_FILE_OBJECT, windows.OWNER_SECURITY_INFORMATION)
	if err != nil {
		return false, err
	}
	tiene, _, err := actual.Owner()
	if err != nil {
		return false, err
	}
	espera, _, err := sd.Owner()
	if err != nil || espera == nil || tiene == nil || !tiene.Equals(espera) {
		return false, nil
	}
	dacl, _, err := sd.DACL()
	if err != nil {
		return false, err
	}
	return true, windows.SetSecurityInfo(h, windows.SE_FILE_OBJECT, soloEstos, nil, nil, dacl, nil)
}
