//go:build windows

package main

import (
	"errors"
	"fmt"
	"time"

	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/svc"
	"golang.org/x/sys/windows/svc/mgr"
)

const nombre = "Antivagos"

// scm es el gestor de servicios de verdad.
type scm struct{}

// con abre el servicio. Si no existe, devuelve si no se hace nada.
func con(f func(*mgr.Service) error) error {
	m, err := mgr.Connect()
	if err != nil {
		return err
	}
	defer m.Disconnect()
	s, err := m.OpenService(nombre)
	if errors.Is(err, windows.ERROR_SERVICE_DOES_NOT_EXIST) {
		return nil
	}
	if err != nil {
		return err
	}
	defer s.Close()
	return f(s)
}

func (scm) Crear(ruta string) error {
	m, err := mgr.Connect()
	if err != nil {
		return err
	}
	defer m.Disconnect()
	config := mgr.Config{
		StartType:   mgr.StartAutomatic,
		DisplayName: "Antivagos: bloqueo de distracciones",
		Description: "Durante el foco, anula en hosts las webs elegidas. Al acabar, las devuelve.",
	}
	if s, err := m.OpenService(nombre); err == nil {
		defer s.Close()
		actual, err := s.Config()
		if err != nil {
			return err
		}
		actual.StartType, actual.DisplayName, actual.Description = config.StartType, config.DisplayName, config.Description
		actual.BinaryPathName = windows.EscapeArg(ruta)
		return errors.Join(s.UpdateConfig(actual), siSeCae(s))
	}
	s, err := m.CreateService(nombre, ruta, config) // ya pone las comillas
	if err != nil {
		return err
	}
	return errors.Join(siSeCae(s), s.Close())
}

// siSeCae hace que Windows lo vuelva a arrancar siempre, también si alguien
// cierra su proceso: al arrancar limpia hosts, y sin él nadie lo haría.
func siSeCae(s *mgr.Service) error {
	otraVez := mgr.RecoveryAction{Type: mgr.ServiceRestart, Delay: 5 * time.Second}
	return errors.Join(
		s.SetRecoveryActions([]mgr.RecoveryAction{otraVez, otraVez, otraVez}, 24*60*60),
		s.SetRecoveryActionsOnNonCrashFailures(true),
	)
}

func (scm) Arrancar() error {
	return con(func(s *mgr.Service) error {
		if err := s.Start(); err != nil {
			return err
		}
		return esperar(s, svc.Running)
	})
}

func (scm) Parar() error { return con(parar) }

func (scm) Quitar() error {
	return con(func(s *mgr.Service) error { return errors.Join(parar(s), s.Delete()) })
}

func parar(s *mgr.Service) error {
	if _, err := s.Control(svc.Stop); err != nil && !errors.Is(err, windows.ERROR_SERVICE_NOT_ACTIVE) {
		return err
	}
	return esperar(s, svc.Stopped)
}

func esperar(s *mgr.Service, quiero svc.State) error {
	var ultimo svc.State
	for range 100 {
		estado, err := s.Query()
		if err != nil {
			return err
		}
		if ultimo = estado.State; ultimo == quiero {
			return nil
		}
		if quiero == svc.Running && ultimo == svc.Stopped {
			break // se ha caído al arrancar
		}
		time.Sleep(150 * time.Millisecond)
	}
	return fmt.Errorf("el servicio se ha quedado en el estado %d", ultimo)
}
