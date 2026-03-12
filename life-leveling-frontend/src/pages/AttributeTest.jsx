import { useState } from "react"
import AttributeBar from "../components/AttributeBar"
import { calculateStrength } from "../utils/strengthCalculator"
import { calculateEndurance } from "../utils/enduranceCalculator"

function AttributeTest() {

  const [biceps, setBiceps] = useState("")
  const [bench, setBench] = useState("")
  const [squat, setSquat] = useState("")
  const [deadlift, setDeadlift] = useState("")
  const [running, setRunning] = useState("")

  const strength = calculateStrength(biceps, bench, squat, deadlift)
  const endurance = calculateEndurance(running)

  return (
    <div className="min-h-screen bg-gray-900 text-white flex justify-center items-center">

      <div className="w-96 bg-gray-800 p-6 rounded-xl">

        <h1 className="text-2xl mb-6 text-center">
          Attribute Test
        </h1>

        <AttributeBar label="Strength" value={strength} />
        <AttributeBar label="Endurance" value={endurance} />

        <div className="mt-6">

          <h2 className="mb-2">Strength Inputs (kg)</h2>

          <input
            type="number"
            placeholder="Biceps"
            value={biceps}
            onChange={(e) => setBiceps(e.target.value)}
            className="w-full mb-2 p-2 text-black rounded"
          />

          <input
            type="number"
            placeholder="Bench Press"
            value={bench}
            onChange={(e) => setBench(e.target.value)}
            className="w-full mb-2 p-2 text-black rounded"
          />

          <input
            type="number"
            placeholder="Squat"
            value={squat}
            onChange={(e) => setSquat(e.target.value)}
            className="w-full mb-2 p-2 text-black rounded"
          />

          <input
            type="number"
            placeholder="Deadlift"
            value={deadlift}
            onChange={(e) => setDeadlift(e.target.value)}
            className="w-full mb-4 p-2 text-black rounded"
          />

          <h2 className="mb-2">Endurance</h2>

          <input
            type="number"
            placeholder="Minutes running"
            value={running}
            onChange={(e) => setRunning(e.target.value)}
            className="w-full p-2 text-black rounded"
          />

        </div>

      </div>

    </div>
  )
}

export default AttributeTest